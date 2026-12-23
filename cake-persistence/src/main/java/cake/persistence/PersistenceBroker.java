package cake.persistence;

import java.util.Collection;
import java.util.ServiceLoader;

import cake.persistence.config.PersistenceConfig;

/**
 * Service Provider Interface (SPI) for Cake Persistence backends.
 * <p>
 * Implementations are discovered at runtime via {@link ServiceLoader}
 * ({@code META-INF/services/cake.persistence.PersistenceBroker}) and initialized
 * through {@link #provider(PersistenceConfig)}.
 */
public interface PersistenceBroker {

    /**
     * Discovers a {@link PersistenceBroker} implementation on the classpath via {@link ServiceLoader}
     * and initializes it with the given configuration.
     *
     * @param config the persistence configuration to apply during startup.
     * @return an initialized, ready-to-use {@link PersistenceBroker} instance.
     * @throws PersistenceException if no {@link PersistenceBroker} implementation is found on the classpath
     *                              or initialization fails.
     */
    static PersistenceBroker provider(PersistenceConfig config) throws PersistenceException {
        return ServiceLoader.load(PersistenceBroker.class).findFirst()
                .orElseThrow(() -> new PersistenceException(
                        "No PersistenceBroker on the classpath"))
                .startUp(config);
    }

    /**
     * Configures and initializes this {@link PersistenceBroker} using the supplied configuration,
     * returning a fully functional instance ready for use.
     *
     * @param config the application persistence configuration instance.
     * @return the initialized concrete {@link PersistenceBroker}.
     * @throws PersistenceException if initialization fails.
     */
    PersistenceBroker startUp(PersistenceConfig config) throws PersistenceException;

    /**
     * Returns the configuration associated with this {@link PersistenceBroker}.
     *
     * @return the active {@link PersistenceConfig}, or {@code null} if not yet started.
     */
    PersistenceConfig getConfig();

    /**
     * Validates and persists an entity in the persistence engine.
     *
     * @param <T>    the entity type (typically a JavaBean POJO).
     * @param entity the entity instance to persist; must not be {@code null}.
     * @return the persisted entity instance.
     * @throws PersistenceException if the entity's package is not registered, its descriptor
     *                              is inconsistent or cannot be updated, or persistence fails.
     */
    <T> T save(T entity) throws PersistenceException;

    /**
     * Retrieves entities matching the identity or filter properties populated on {@code entity}.
     * <p>
     * For example, if an entity is identified by {@code entityId}, setting that property filters
     * by that identity; for composite keys, all relevant key properties should be set. Returns a
     * collection because a partial filter may match multiple records.
     *
     * @param <T>    the entity type.
     * @param entity an example entity instance populated with the filter/identity properties.
     * @return a collection of matching entities (never {@code null}, empty if none match).
     * @throws PersistenceException if the query fails.
     */
    <T> Collection<T> retrieve(T entity) throws PersistenceException;
}
