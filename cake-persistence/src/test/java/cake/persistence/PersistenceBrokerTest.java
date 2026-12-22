package cake.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import cake.persistence.config.PersistenceConfig;
import cake.persistence.config.PersistenceConfig.Mapping;

/**
 * Unit tests for {@link PersistenceBroker#provider(PersistenceConfig)} covering both
 * service-found and service-not-found outcomes using isolated context {@link ClassLoader}s.
 */
class PersistenceBrokerTest {

    private static final String SERVICE_FILE = "META-INF/services/" + PersistenceBroker.class.getName();

    @Test
    void providerReturnsImplementationWhenPresent(@TempDir Path tempDir) throws Exception {
        // Create META-INF/services/cake.persistence.PersistenceBroker in a temp directory
        // (automatically erased by JUnit @TempDir after the test completes).
        Path serviceFile = tempDir.resolve(SERVICE_FILE);
        Files.createDirectories(serviceFile.getParent());
        Files.writeString(serviceFile, SqlPersistenceBroker.class.getName());

        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.EXISTED);
        config.addPersistedPackage("cake.userapp.dao");

        ClassLoader parent = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(new URL[] { tempDir.toUri().toURL() }, parent)) {
            PersistenceBroker broker = withContextClassLoader(loader, () -> PersistenceBroker.provider(config));
            assertNotNull(broker);
            SqlPersistenceBroker sqlBroker = assertInstanceOf(SqlPersistenceBroker.class, broker);
            assertSame(config, sqlBroker.getConfig());
        }
    }

    @Test
    void providerThrowsWhenNoImplementationPresent() {
        // Hide META-INF/services/cake.persistence.PersistenceBroker from the context ClassLoader
        // so ServiceLoader finds no provider even if a service file exists on the test classpath.
        ClassLoader parent = Thread.currentThread().getContextClassLoader();
        ClassLoader emptyServiceLoader = new ClassLoader(parent) {
            @Override
            public Enumeration<URL> getResources(String name) throws IOException {
                if (SERVICE_FILE.equals(name)) {
                    return Collections.emptyEnumeration();
                }
                return super.getResources(name);
            }
        };

        PersistenceConfig config = new PersistenceConfig();
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> withContextClassLoader(emptyServiceLoader, () -> PersistenceBroker.provider(config)));
        assertEquals("No PersistenceBroker on the classpath", ex.getMessage());
    }

    /**
     * Temporarily swaps the thread context {@link ClassLoader} used by
     * {@link java.util.ServiceLoader#load(Class)} and always restores the original loader afterward.
     */
    private static <T> T withContextClassLoader(ClassLoader loader, Supplier<T> action) {
        Thread current = Thread.currentThread();
        ClassLoader original = current.getContextClassLoader();
        current.setContextClassLoader(loader);
        try {
            return action.get();
        } finally {
            current.setContextClassLoader(original);
        }
    }
}
