package cake.core.configuration;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

class ConfigHandleTest {

    private static final String ENV = ConfigHandle.ENV_VAR;

    // ---------------------------------------------------------------- helpers

    private static void write(Path dir, String name, String content) throws IOException {
        Files.createDirectories(dir);
        Files.writeString(dir.resolve(name), content);
    }

    private static void restore(String key, String oldValue) {
        if (oldValue == null) System.clearProperty(key);
        else                  System.setProperty(key, oldValue);
    }

    private static void invokeFlatten(String prefix, Object node, Properties props) {
        try {
            var m = ConfigHandle.class.getDeclaredMethod(
                    "flatten", String.class, Object.class, Properties.class);
            m.setAccessible(true);
            m.invoke(null, prefix, node, props);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // ----------------------------------------------------------- environment

    @Test
    @DisplayName("environment name prefers the system property over the env var")
    void environmentNameFromSystemProperty() {
        String old = System.getProperty(ENV);
        try {
            System.setProperty(ENV, "prod");
            assertEquals(Optional.of("prod"), ConfigHandle.environmentName());
        } finally {
            restore(ENV, old);
        }
    }

    @Test
    @DisplayName("environment name is empty when nothing is set")
    void environmentNameUnset() {
        String old = System.getProperty(ENV);
        try {
            System.clearProperty(ENV);
            if (System.getenv(ENV) == null || System.getenv(ENV).isBlank()) {
                assertEquals(Optional.empty(), ConfigHandle.environmentName());
            }
        } finally {
            restore(ENV, old);
        }
    }

    // ------------------------------------------------------------- systemProps

    @Test
    @DisplayName("-D properties with a dot are applied; non-dotted keys are ignored")
    void systemPropertiesApplied() {
        String old = System.getProperty("app.test.port");
        try {
            System.setProperty("app.test.port", "7070");
            System.setProperty("plainkey", "ignored");

            Configuration conf = ConfigHandle.configuration(c -> {});

            assertEquals(Optional.of("7070"), conf.root().get("app.test.port"));
            assertFalse(conf.root().contains("plainkey"));
        } finally {
            restore("app.test.port", old);
            System.clearProperty("plainkey");
        }
    }

    // ------------------------------------------------------------- properties

    @Test
    @DisplayName("properties main file is applied; env-suffixed properties overrides it")
    void propertiesMainAndEnv(@TempDir Path tmp) throws IOException {
        Path meta = tmp.resolve("META-INF");
        write(meta, "cake-config.properties", "app.name=main\napp.port=8080\n");
        write(meta, "cake-config-dev.properties", "app.port=9090\n");

        String oldDir = System.getProperty("user.dir");
        String oldEnv = System.getProperty(ENV);
        try {
            System.setProperty("user.dir", tmp.toString());
            System.setProperty(ENV, "dev");

            Configuration conf = ConfigHandle.configuration(c -> {});

            assertEquals(Optional.of("main"), conf.root().get("app.name"));
            assertEquals(Optional.of("9090"), conf.root().get("app.port"));
        } finally {
            restore("user.dir", oldDir);
            restore(ENV, oldEnv);
        }
    }

    // ------------------------------------------------------------ main choice

    @Test
    @DisplayName("newest main file wins when both properties and yaml exist")
    void newestMainWins(@TempDir Path tmp) throws IOException {
        Path meta = tmp.resolve("META-INF");
        write(meta, "cake-config.properties", "app.winner=properties\n");
        Path yaml = meta.resolve("cake-config.yaml");
        Files.writeString(yaml, "app:\n  winner: yaml\n");

        long now = System.currentTimeMillis();
        Files.setLastModifiedTime(meta.resolve("cake-config.properties"),
                FileTime.fromMillis(now - 10_000));
        Files.setLastModifiedTime(yaml, FileTime.fromMillis(now));

        String oldDir = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", tmp.toString());
            try {
                Configuration conf = ConfigHandle.configuration(c -> {});
                assertEquals(Optional.of("yaml"), conf.root().get("app.winner"));
            } catch (IllegalStateException e) {
                Assumptions.assumeTrue(false,
                        "SnakeYAML not on classpath: " + e.getMessage());
            }
        } finally {
            restore("user.dir", oldDir);
        }
    }

    @Test
    @DisplayName("ties on last-modified time break in properties -> yaml -> yml order")
    void tieBreakOrder(@TempDir Path tmp) throws IOException {
        Path meta = tmp.resolve("META-INF");
        write(meta, "cake-config.properties", "app.winner=properties\n");
        Path yaml = meta.resolve("cake-config.yaml");
        Files.writeString(yaml, "app:\n  winner: yaml\n");

        FileTime same = FileTime.fromMillis(1_700_000_000_000L);
        Files.setLastModifiedTime(meta.resolve("cake-config.properties"), same);
        Files.setLastModifiedTime(yaml, same);

        String oldDir = System.getProperty("user.dir");
        try {
            System.setProperty("user.dir", tmp.toString());
            Configuration conf = ConfigHandle.configuration(c -> {});
            assertEquals(Optional.of("properties"), conf.root().get("app.winner"));
        } finally {
            restore("user.dir", oldDir);
        }
    }

    // ------------------------------------------------------------ list flatten

    @Test
    @DisplayName("yaml list of scalars becomes a comma-joined string")
    void yamlListJoined() {
        Properties props = new Properties();
        invokeFlatten("cake.persistence.config.mapping",
                List.of("existed", "created", "updatable"), props);
        assertEquals("existed,created,updatable",
                props.getProperty("cake.persistence.config.mapping"));
    }

    @Test
    @DisplayName("yaml list of maps flattens with index segments")
    void yamlListOfMaps() {
        Properties props = new Properties();
        invokeFlatten("servers",
                List.of(Map.of("host", "a"), Map.of("host", "b")), props);
        assertEquals("a", props.getProperty("servers.0.host"));
        assertEquals("b", props.getProperty("servers.1.host"));
    }

    @Test
    @DisplayName("yaml null value becomes an empty string property")
    void yamlNullBecomesEmpty() {
        Properties props = new Properties();
        invokeFlatten("app.empty", null, props);
        assertEquals("", props.getProperty("app.empty"));
    }

    // ------------------------------------------------------------- ordering

    @Test
    @DisplayName("full hierarchy: default < file < -D")
    void fullHierarchy(@TempDir Path tmp) throws IOException {
        Path meta = tmp.resolve("META-INF");
        write(meta, "cake-config.properties", "app.port=8080\napp.name=file\n");

        String oldDir = System.getProperty("user.dir");
        String oldPort = System.getProperty("app.port");
        String oldEnv = System.getProperty(ENV);
        try {
            System.setProperty("user.dir", tmp.toString());
            System.clearProperty(ENV);
            System.setProperty("app.port", "7070");

            Configuration conf = ConfigHandle.configuration(c -> {
                c.root().put("app.port", "1111");        // default
                c.root().put("app.name", "default");
                c.root().put("app.only.default", "x");
            });

            assertEquals(Optional.of("7070"), conf.root().get("app.port"));
            assertEquals(Optional.of("file"), conf.root().get("app.name"));
            assertEquals(Optional.of("x"),    conf.root().get("app.only.default"));
        } finally {
            restore("user.dir", oldDir);
            restore("app.port", oldPort);
            restore(ENV, oldEnv);
        }
    }
}
