package cake.persistence;

import java.util.ServiceLoader;

import cake.persistence.config.PersistenceConfig;

public interface PersistenceBroker {
    static PersistenceBroker provider(PersistenceConfig config) {
        return ServiceLoader.load(PersistenceBroker.class).findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No PersistenceBroker on the classpath"))
            .startUp(config);
    }

    public PersistenceBroker startUp(PersistenceConfig config);
}
