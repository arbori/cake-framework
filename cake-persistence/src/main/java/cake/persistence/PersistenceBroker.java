package cake.persistence;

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
     * @param config The persistence configuration to apply during startup.
     * @return An initialized, ready-to-use {@link PersistenceBroker} instance.
     * @throws IllegalStateException if no {@link PersistenceBroker} implementation is found on the classpath.
     */
    static PersistenceBroker provider(PersistenceConfig config) {
        return ServiceLoader.load(PersistenceBroker.class).findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No PersistenceBroker on the classpath"))
            .startUp(config);
    }

    /**
     * Configures and initializes this {@link PersistenceBroker} using the supplied configuration,
     * returning a fully functional instance ready for use.
     *
     * @param config The application persistence configuration instance.
     * @return The initialized concrete {@link PersistenceBroker}.
     */
    PersistenceBroker startUp(PersistenceConfig config);
}
