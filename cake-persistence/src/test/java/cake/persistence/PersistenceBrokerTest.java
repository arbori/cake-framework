package cake.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import cake.persistence.config.PersistenceConfig;
import cake.persistence.config.PersistenceConfig.Mapping;

/**
 * Unit tests for {@link PersistenceBroker#provider(PersistenceConfig)} and
 * {@link AbstractPersistenceBroker#save(Object)} / descriptor verification.
 */
class PersistenceBrokerTest {

    private static final String SERVICE_FILE = "META-INF/services/" + PersistenceBroker.class.getName();

    public static class SampleEntity {
        private Long sampleEntityId;
        private String label;

        public Long getSampleEntityId() {
            return sampleEntityId;
        }

        public void setSampleEntityId(Long sampleEntityId) {
            this.sampleEntityId = sampleEntityId;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }
    }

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
        PersistenceException ex = assertThrows(PersistenceException.class,
                () -> withContextClassLoader(emptyServiceLoader, () -> PersistenceBroker.provider(config)));

        assertEquals("No PersistenceBroker on the classpath", ex.getMessage());
    }

    @Test
    void saveCreatesDescriptorAndPersistsEntityWhenMappingCreated() throws PersistenceException {
        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.CREATED);
        config.addPersistedPackage(SampleEntity.class.getPackageName());

        SqlPersistenceBroker broker = (SqlPersistenceBroker) new SqlPersistenceBroker().startUp(config);
        SampleEntity entity = new SampleEntity();

        SampleEntity saved = broker.save(entity);

        assertSame(entity, saved);
        assertEquals(List.of(entity), broker.getPersistedEntities());
        assertEquals(1, broker.findDescriptors(new EntityDescriptor(SampleEntity.class)).size());
    }

    @Test
    void saveThrowsWhenDescriptorMissingAndMappingExisted() throws PersistenceException {
        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.EXISTED);
        config.addPersistedPackage(SampleEntity.class.getPackageName());

        SqlPersistenceBroker broker = (SqlPersistenceBroker) new SqlPersistenceBroker().startUp(config);

        PersistenceException ex = assertThrows(PersistenceException.class, () -> broker.save(new SampleEntity()));
        assertTrue(ex.getMessage().contains("No descriptor found"));
    }

    @Test
    void saveRejectsEntityOutsideConfiguredPackages() throws PersistenceException {
        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.EXISTED);
        config.addPersistedPackage("com.other.pkg");

        SqlPersistenceBroker broker = (SqlPersistenceBroker) new SqlPersistenceBroker().startUp(config);

        PersistenceException ex = assertThrows(PersistenceException.class, () -> broker.save(new SampleEntity()));
        assertTrue(ex.getMessage().contains(SampleEntity.class.getName()));
    }

    @Test
    void saveRejectsChangedDescriptorWhenMappingNotUpdatable() throws PersistenceException {
        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.EXISTED);
        config.addPersistedPackage(SampleEntity.class.getPackageName());

        SqlPersistenceBroker broker = (SqlPersistenceBroker) new SqlPersistenceBroker().startUp(config);
        EntityDescriptor staleDescriptor = new EntityDescriptor(
                SampleEntity.class, "stale_name", List.of(), List.of());
        broker.seedDescriptors(SampleEntity.class, List.of(staleDescriptor));

        PersistenceException ex = assertThrows(PersistenceException.class, () -> broker.save(new SampleEntity()));
        assertTrue(ex.getMessage().contains("cannot be updated"));
    }

    @Test
    void saveUpdatesChangedDescriptorWhenMappingUpdatable() throws PersistenceException {
        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.UPDATABLE);
        config.addPersistedPackage(SampleEntity.class.getPackageName());

        SqlPersistenceBroker broker = (SqlPersistenceBroker) new SqlPersistenceBroker().startUp(config);
        EntityDescriptor staleDescriptor = new EntityDescriptor(
                SampleEntity.class, "stale_name", List.of(), List.of());
        broker.seedDescriptors(SampleEntity.class, List.of(staleDescriptor));

        broker.save(new SampleEntity());

        EntityDescriptor current = new EntityDescriptor(SampleEntity.class);
        assertEquals(List.of(current), List.copyOf(broker.findDescriptors(current)));
    }

    @Test
    void saveThrowsWhenMultipleDescriptorsExist() throws PersistenceException {
        PersistenceConfig config = new PersistenceConfig();
        config.setMapping(Mapping.UPDATABLE);
        config.addPersistedPackage(SampleEntity.class.getPackageName());

        SqlPersistenceBroker broker = (SqlPersistenceBroker) new SqlPersistenceBroker().startUp(config);
        EntityDescriptor current = new EntityDescriptor(SampleEntity.class);
        broker.seedDescriptors(SampleEntity.class, List.of(current, current));

        PersistenceException ex = assertThrows(PersistenceException.class, () -> broker.save(new SampleEntity()));
        assertTrue(ex.getMessage().contains("More than one descriptor"));
    }

    @FunctionalInterface
    private interface BrokerSupplier<T> {
        T get() throws PersistenceException;
    }

    /**
     * Temporarily swaps the thread context {@link ClassLoader} used by
     * {@link java.util.ServiceLoader#load(Class)} and always restores the original loader afterward.
     */
    private static <T> T withContextClassLoader(ClassLoader loader, BrokerSupplier<T> action)
            throws PersistenceException {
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
