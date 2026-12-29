package cake.core.configuration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationTest {

    private Configuration conf;

    @BeforeEach
    void setUp() {
        conf = new Configuration();
    }

    // -------------------------------------------------------------- fixtures

    static class Simple {
        private String name = "default";
        private int count = 1;
    }

    static class Nested {
        private String host = "localhost";
        private Simple simple = new Simple();
    }

    static class CakeWebConfig {
        private int port = 8080;
        private String contextPath = "";
        private String baseDir = "/tmp";
        private String basePackage = "";

        public int getPort() { return port; }
        public String getContextPath() { return contextPath; }
        public String getBaseDir() { return baseDir; }
        public String getBasePackage() { return basePackage; }
    }

    // ---------------------------------------------------------- constructor

    @Test
    @DisplayName("no-arg constructor produces an empty tree")
    void emptyConstructor() {
        assertTrue(conf.root().getChildren().isEmpty());
        assertEquals(Optional.empty(), conf.root().get("anything"));
    }

    @Test
    @DisplayName("sources apply in order; later overrides earlier")
    void sourcesAppliedInOrder() {        
        Configuration layered = new Configuration(List.of(
            c -> {
                c.root().put("app.name", "from-code");
                c.root().put("app.port", "8080");
            },

            c -> {
                c.root().put("app.port", "9090");
                c.root().put("app.host", "localhost");
            }, 
            
            c -> c.root().put("app.port", "7070"))
        );

        assertEquals(Optional.of("from-code"), layered.root().get("app.name"));
        assertEquals(Optional.of("localhost"), layered.root().get("app.host"));
        assertEquals(Optional.of("7070"),      layered.root().get("app.port"));
    }

    @Test
    @DisplayName("three-arg convenience constructor: code, file, -D")
    void threeArgConstructor() {
        Configuration layered = new Configuration(
                c -> c.root().put("port", "8080"),
                c -> c.root().put("port", "9090"),
                c -> c.root().put("port", "7070"));
        assertEquals(Optional.of("7070"), layered.root().get("port"));
    }

    @Test
    @DisplayName("later source overrides only the keys it sets")
    void partialOverride() {
        Configuration layered = new Configuration(List.of(
                c -> { c.root().put("a", "1"); c.root().put("b", "2"); },
                c ->   c.root().put("b", "22")
        ));
        assertEquals(Optional.of("1"),  layered.root().get("a"));
        assertEquals(Optional.of("22"), layered.root().get("b"));
    }

    @Test
    @DisplayName("constructor rejects null list or null elements")
    void constructorRejectsNulls() {
        assertThrows(NullPointerException.class,
                () -> new Configuration((List<ConfigSource>) null));
        assertThrows(NullPointerException.class,
                () -> new Configuration(List.of((ConfigSource) null)));
    }

    // --------------------------------------------------------------- addConfig

    @Test
    @DisplayName("addConfig writes one leaf per declared field")
    void addConfigWritesLeaves() {
        conf.addConfig("app", new Simple());
        assertEquals(Optional.of("default"), conf.root().get("app.name"));
        assertEquals(Optional.of("1"),       conf.root().get("app.count"));
    }

    @Test
    @DisplayName("addConfig recurses into nested beans")
    void addConfigRecurses() {
        conf.addConfig("app", new Nested());
        assertEquals(Optional.of("localhost"), conf.root().get("app.host"));
        assertEquals(Optional.of("default"),   conf.root().get("app.simple.name"));
        assertEquals(Optional.of("1"),         conf.root().get("app.simple.count"));
    }

    @Test
    @DisplayName("addConfig stores null fields as explicit null")
    void addConfigNullField() {
        Simple s = new Simple();
        s.name = null;
        conf.addConfig("app", s);
        assertTrue(conf.root().contains("app.name"));
        assertFalse(conf.root().get("app.name").isPresent());
    }

    @Test
    @DisplayName("addConfig rejects null/empty key or null object")
    void addConfigRejectsNulls() {
        assertThrows(IllegalArgumentException.class, () -> conf.addConfig(null, new Simple()));
        assertThrows(IllegalArgumentException.class, () -> conf.addConfig("", new Simple()));
        assertThrows(IllegalArgumentException.class, () -> conf.addConfig("app", null));
    }

    // ----------------------------------------------------------- retrieveConfig

    @Test
    @DisplayName("retrieveConfig fills matching fields and converts by field type")
    void retrieveConfigFills() {
        conf.root().put("cake.web.config.port", "9090");
        conf.root().put("cake.web.config.contextPath", "/app");

        CakeWebConfig web = conf.retrieveConfig("cake.web.config", new CakeWebConfig());

        assertEquals(9090,   web.getPort());
        assertEquals("/app", web.getContextPath());
        assertEquals("/tmp", web.getBaseDir());       // absent -> default
        assertEquals("",     web.getBasePackage());   // absent -> default
    }

    @Test
    @DisplayName("retrieveConfig leaves absent fields at their initializers")
    void retrieveConfigKeepsDefaults() {
        conf.root().put("cake.web.config.port", "9090");

        CakeWebConfig web = conf.retrieveConfig("cake.web.config", new CakeWebConfig());

        assertEquals(9090,   web.getPort());
        assertEquals("",     web.getContextPath());
        assertEquals("/tmp", web.getBaseDir());
        assertEquals("",     web.getBasePackage());
    }

    @Test
    @DisplayName("retrieveConfig recurses into nested beans, instantiating them if null")
    void retrieveConfigRecurses() {
        conf.root().put("app.host", "prod-host");
        conf.root().put("app.simple.name", "prod");
        conf.root().put("app.simple.count", "42");

        Nested n = conf.retrieveConfig("app", new Nested());

        assertEquals("prod-host", n.host);
        assertEquals("prod",      n.simple.name);
        assertEquals(42,          n.simple.count);
    }

    @Test
    @DisplayName("retrieveConfig creates a nested bean when the field is null")
    void retrieveConfigInstantiatesNullNested() {
        class Holder {
            Simple nested = null;
        }

        conf.root().put("h.nested.name", "x");
        conf.root().put("h.nested.count", "5");

        Holder h = conf.retrieveConfig("h", new Holder());

        assertNotNull(h.nested, "nested bean should have been instantiated");
        assertEquals("x", h.nested.name);
        assertEquals(5,   h.nested.count);
    }

    static class NullNestedHolder {
        private Simple child;      // null by default
    }

    @Test
    @DisplayName("null nested bean field is instantiated and filled")
    void retrieveConfigInstantiatesNullNestedField() {
        conf.root().put("h.child.name", "x");
        conf.root().put("h.child.count", "5");

        NullNestedHolder h = conf.retrieveConfig("h", new NullNestedHolder());

        assertNotNull(h.child);
        assertEquals("x", h.child.name);
        assertEquals(5,   h.child.count);
    }

    @Test
    @DisplayName("retrieveConfig with empty key reads from the root")
    void retrieveConfigRoot() {
        conf.root().put("port", "9090");
        CakeWebConfig web = conf.retrieveConfig("", new CakeWebConfig());
        assertEquals(9090, web.getPort());
    }

    @Test
    @DisplayName("retrieveConfig rejects null key or target")
    void retrieveConfigRejectsNulls() {
        assertThrows(IllegalArgumentException.class,
                () -> conf.retrieveConfig(null, new Simple()));
        assertThrows(IllegalArgumentException.class,
                () -> conf.retrieveConfig("app", null));
    }

    @Test
    @DisplayName("retrieveConfig converts a value that cannot fit the field type by throwing")
    void retrieveConfigBadTypeThrows() {
        conf.root().put("cake.web.config.port", "not-a-number");
        // Conversion.convert("not-a-number", Integer.class) -> ClassCastException
        assertThrows(ClassCastException.class,
                () -> conf.retrieveConfig("cake.web.config", new CakeWebConfig()));
    }

    // ----------------------------------------------------------- end-to-end

    @Test
    @DisplayName("end-to-end: code defaults, file, -D, then retrieve")
    void endToEnd() {
        Properties fileProps = new Properties();
        fileProps.setProperty("cake.web.config.port", "9090");
        fileProps.setProperty("cake.web.config.contextPath", "/app");

        Configuration conf = new Configuration(List.of(
                c -> c.addConfig("cake.web.config", new CakeWebConfig()),  // 8080
                c -> c.applyProperties(fileProps),                         // 9090, /app
                c -> c.root().put("cake.web.config.port", "7070")          // -D wins
        ));

        CakeWebConfig web = conf.retrieveConfig("cake.web.config", new CakeWebConfig());

        assertEquals(7070,   web.getPort());          // -D wins
        assertEquals("/app", web.getContextPath());   // file wins
        assertEquals("/tmp", web.getBaseDir());       // code default survives
        assertEquals("",     web.getBasePackage());   // code default survives
    }

    @Test
    @DisplayName("addConfig and retrieveConfig round-trip")
    void roundTrip() {
        CakeWebConfig original = new CakeWebConfig();
        conf.addConfig("cake.web.config", original);

        CakeWebConfig restored = conf.retrieveConfig("cake.web.config", new CakeWebConfig());

        assertEquals(original.getPort(),        restored.getPort());
        assertEquals(original.getContextPath(), restored.getContextPath());
        assertEquals(original.getBaseDir(),     restored.getBaseDir());
        assertEquals(original.getBasePackage(), restored.getBasePackage());
    }
}