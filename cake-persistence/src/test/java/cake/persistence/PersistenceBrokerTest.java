package cake.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import cake.persistence.query.QueryBuilder;

/**
 * Unit tests for {@link PersistenceBroker#provider()} covering both service
 * discovery outcomes
 * without polluting {@code src/test/resources} with permanent
 * {@code META-INF/services} files.
 */
class PersistenceBrokerTest {

    private static final String SERVICE_FILE = "META-INF/services/" + PersistenceBroker.class.getName();

    /**
     * Minimal test double for {@link PersistenceBroker}. Must be
     * {@code public static} with a
     * public no-arg constructor so {@link java.util.ServiceLoader} can instantiate
     * it.
     */
    public static class StubPersistenceBroker implements PersistenceBroker {

        @Override
        public <E> QueryBuilder<E> query(Class<E> entity) {
            throw new UnsupportedOperationException("Unimplemented method 'query'");
        }
    }

    @Test
    void providerReturnsImplementationWhenPresent(@TempDir Path tempDir) throws Exception {
        // Register the stub in a temporary directory instead of src/test/resources so
        // other tests
        // and downstream consumers are not affected by a test-only service
        // registration.
        Path serviceFile = tempDir.resolve(SERVICE_FILE);
        Files.createDirectories(serviceFile.getParent());
        Files.writeString(serviceFile, StubPersistenceBroker.class.getName());

        ClassLoader parent = Thread.currentThread().getContextClassLoader();
        try (URLClassLoader loader = new URLClassLoader(new URL[] { tempDir.toUri().toURL() }, parent)) {
            PersistenceBroker broker = withContextClassLoader(loader, PersistenceBroker::provider);
            assertInstanceOf(StubPersistenceBroker.class, broker);
        }
    }

    @Test
    void providerThrowsWhenNoImplementationPresent() {
        // Hide any META-INF/services entry for PersistenceBroker so this test remains
        // deterministic
        // even if a real implementation is added to the classpath later.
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

        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> withContextClassLoader(emptyServiceLoader, PersistenceBroker::provider));
        assertEquals("No PersistenceBroker on the classpath", ex.getMessage());
    }

    /**
     * Temporarily swaps the thread context {@link ClassLoader} (which
     * {@link java.util.ServiceLoader#load(Class)}
     * uses to locate service providers) and always restores the original loader
     * afterward.
     */
    private static <T> T withContextClassLoader(ClassLoader loader, java.util.function.Supplier<T> action) {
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
