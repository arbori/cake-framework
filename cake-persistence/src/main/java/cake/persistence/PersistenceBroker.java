package cake.persistence;

import java.util.ServiceLoader;

public interface PersistenceBroker {
    static PersistenceBroker provider() {
        return ServiceLoader.load(PersistenceBroker.class).findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No PersistenceBroker on the classpath"));
    }
}
