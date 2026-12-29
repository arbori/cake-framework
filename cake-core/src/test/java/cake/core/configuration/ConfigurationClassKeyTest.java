package cake.core.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ConfigurationClassKeyTest {

    static class UsesDefault implements ConfigurationClass {
        // no baseKey() declared
    }

    static class DeclaresOwn implements ConfigurationClass {
        public static String baseKey() { return "my.own"; }
    }

    @Test
    @DisplayName("class without baseKey() falls back to the framework default")
    void fallbackToDefault() {
        assertEquals("cake.core",
                ConfigurationClass.resolveBaseKey(UsesDefault.class));
    }

    @Test
    @DisplayName("class with its own baseKey() is resolved without instantiating")
    void ownKey() {
        assertEquals("my.own",
                ConfigurationClass.resolveBaseKey(DeclaresOwn.class));
        assertEquals("cake.web.server",
                ConfigurationClass.resolveBaseKey(CakeWebConfig.class));
    }

    @Test
    @DisplayName("framework default is available without an instance")
    void interfaceDefault() {
        assertEquals("cake.core", ConfigurationClass.baseKey());
    }

    @Test
    @DisplayName("addConfig(bean) writes leaves at baseKey + '.' + fieldName")
    void addBeanUsesResolvedKey() {
        Configuration conf = new Configuration();
        conf.addConfig(new CakeWebConfig());
        assertTrue(conf.root().contains("cake.web.server.port"));
        assertTrue(conf.root().contains("cake.web.server.contextPath"));
    }

    @Test
    @DisplayName("retrieveConfig(target) reads leaves from the resolved subtree")
    void retrieveUsesResolvedKey() {
        Configuration conf = new Configuration();
        conf.root().put("cake.web.server.port", "9090");
        CakeWebConfig target = new CakeWebConfig();
        conf.retrieveConfig(target);
        assertEquals(9090, target.getPort());
    }
}