package cake.persistence;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

import cake.persistence.config.PersistenceConfig;
import cake.persistence.config.PersistenceConfig.Mapping;

/**
 * Base {@link PersistenceBroker} implementation using the Template Method
 * pattern.
 * <p>
 * Handles configuration validation, per-entity {@link EntityDescriptor} caching
 * and
 * structural verification, while delegating engine-specific startup,
 * persistence,
 * retrieval, and descriptor storage to {@code protected} subclass hooks.
 */
public abstract class AbstractPersistenceBroker implements PersistenceBroker {

    private final Map<Class<?>, EntityDescriptor> descriptorCache = new ConcurrentHashMap<>();
    private PersistenceConfig config;

    @Override
    public final PersistenceBroker startUp(PersistenceConfig config) throws PersistenceException {
        this.config = Objects.requireNonNull(config, "PersistenceConfig must not be null");
        this.descriptorCache.clear();
        onStartUp(config);
        return this;
    }

    /**
     * Hook for subclasses to initialize their underlying persistence engine (e.g.,
     * data source or schema).
     *
     * @param config the validated persistence configuration.
     * @throws PersistenceException if engine initialization fails.
     */
    protected abstract void onStartUp(PersistenceConfig config) throws PersistenceException;

    @Override
    public PersistenceConfig getConfig() {
        return config;
    }

    @Override
    public final <T> T save(T entity) throws PersistenceException {
        if (entity == null) {
            throw new PersistenceException("Entity must not be null");
        }
        if (config == null) {
            throw new PersistenceException("PersistenceBroker has not been started");
        }
        if (!config.getPersistedPackage().contains(entity.getClass().getPackageName())) {
            throw new PersistenceException(
                    String.format("The entity %s is not part of persistence packages", entity.getClass().getName()));
        }

        EntityDescriptor entityDescriptor = descriptorCache.computeIfAbsent(
                entity.getClass(), EntityDescriptor::new);

        checkEntityDescriptor(entityDescriptor);

        return persist(entity);
    }

    /**
     * Verifies that the persisted metadata for {@code entityDescriptor} matches the
     * current
     * entity structure: creates it if missing, updates it if
     * {@link Mapping#UPDATABLE} is enabled,
     * or throws {@link PersistenceException} on incompatible changes or duplicate
     * descriptors.
     *
     * @param entityDescriptor the descriptor for the entity being saved.
     * @throws PersistenceException if multiple descriptors exist or an incompatible
     *                              change
     *                              is detected when mapping is not
     *                              {@link Mapping#UPDATABLE}.
     */
    protected void checkEntityDescriptor(EntityDescriptor entityDescriptor) throws PersistenceException {
        Collection<EntityDescriptor> descriptors = findDescriptors(entityDescriptor);
        Mapping mapping = Mapping.valueOf(config.getMapping());

        if (descriptors.isEmpty()) {
            switch (mapping) {
                case CREATED, UPDATABLE -> saveDescriptor(entityDescriptor);
                case EXISTED -> throw new PersistenceException(
                        "No descriptor found in persistence engine for " + entityDescriptor.type().getName());
            }
            return;
        }

        if (descriptors.size() == 1) {
            EntityDescriptor existing = descriptors.iterator().next();
            if (!existing.equals(entityDescriptor)) {
                if (mapping == Mapping.UPDATABLE) {
                    updateDescriptor(entityDescriptor);
                } else {
                    throw new PersistenceException(
                            "The " + entityDescriptor.type().getName()
                                    + " entity descriptor cannot be updated in persistence engine");
                }
            }
            return;
        }

        throw new PersistenceException(
                "Descriptor inconsistency. More than one descriptor was found in persistence engine for "
                        + entityDescriptor.type().getName());
    }

    /**
     * Performs the low-level persistence of a validated entity in the underlying
     * engine.
     *
     * @param <T>    the entity type.
     * @param entity the validated entity instance to persist.
     * @return the persisted entity instance.
     * @throws PersistenceException if the persistence operation fails.
     */
    protected abstract <T> T persist(T entity) throws PersistenceException;

    /**
     * Finds stored {@link EntityDescriptor} records matching
     * {@code entityDescriptor}.
     *
     * @param entityDescriptor the descriptor to look up.
     * @return matching descriptors (empty if none exist).
     * @throws PersistenceException if querying descriptor metadata fails.
     */
    protected abstract Collection<EntityDescriptor> findDescriptors(EntityDescriptor entityDescriptor)
            throws PersistenceException;

    /**
     * Persists a newly discovered {@link EntityDescriptor} in the persistence
     * engine.
     *
     * @param entityDescriptor the descriptor to save.
     * @throws PersistenceException if saving the descriptor fails.
     */
    protected abstract void saveDescriptor(EntityDescriptor entityDescriptor) throws PersistenceException;

    /**
     * Updates an existing {@link EntityDescriptor} in the persistence engine when
     * {@link Mapping#UPDATABLE} is active.
     *
     * @param entityDescriptor the updated descriptor.
     * @throws PersistenceException if updating the descriptor fails.
     */
    protected abstract void updateDescriptor(EntityDescriptor entityDescriptor) throws PersistenceException;
}
