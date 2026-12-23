package cake.persistence;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import cake.persistence.config.PersistenceConfig;

public class AbstractSqlPersistenceBroker extends AbstractPersistenceBroker {

    private final Map<Class<?>, List<EntityDescriptor>> descriptors = new ConcurrentHashMap<>();
    private final List<Object> persistedEntities = new ArrayList<>();

    @Override
    protected void onStartUp(PersistenceConfig config) throws PersistenceException {
        // No-op for in-memory test double
    }

    @Override
    protected <T> T persist(T entity) throws PersistenceException {
        persistedEntities.add(entity);
        return entity;
    }

    @Override
    public <T> Collection<T> retrieve(T entity) throws PersistenceException {
        return List.of();
    }

    @Override
    protected Collection<EntityDescriptor> findDescriptors(EntityDescriptor entityDescriptor)
            throws PersistenceException {
        return descriptors.getOrDefault(entityDescriptor.type(), List.of());
    }

    @Override
    protected void saveDescriptor(EntityDescriptor entityDescriptor) throws PersistenceException {
        descriptors.put(entityDescriptor.type(), new ArrayList<>(List.of(entityDescriptor)));
    }

    @Override
    protected void updateDescriptor(EntityDescriptor entityDescriptor) throws PersistenceException {
        descriptors.put(entityDescriptor.type(), new ArrayList<>(List.of(entityDescriptor)));
    }

    public List<Object> getPersistedEntities() {
        return List.copyOf(persistedEntities);
    }

    public void seedDescriptors(Class<?> type, List<EntityDescriptor> seeded) {
        descriptors.put(type, new ArrayList<>(seeded));
    }
}
