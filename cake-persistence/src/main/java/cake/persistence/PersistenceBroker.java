package cake.persistence;

import java.util.ServiceLoader;

import cake.persistence.query.QueryBuilder;

public interface PersistenceBroker {
    static PersistenceBroker provider() {
        return ServiceLoader.load(PersistenceBroker.class).findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No PersistenceBroker on the classpath"));
    }

    public <E> QueryBuilder<E> query(Class<E> entity);
}
