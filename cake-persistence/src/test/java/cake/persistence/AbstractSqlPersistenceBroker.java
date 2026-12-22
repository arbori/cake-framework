package cake.persistence;

import cake.persistence.config.PersistenceConfig;

public class AbstractSqlPersistenceBroker implements PersistenceBroker {

    private PersistenceConfig config;

    @Override
    public PersistenceBroker startUp(PersistenceConfig config) {
        this.config = config;
        return this;
    }

    public PersistenceConfig getConfig() {
        return config;
    }
}
