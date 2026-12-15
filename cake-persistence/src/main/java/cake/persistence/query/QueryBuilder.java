package cake.persistence.query;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

import cake.persistence.exception.AssociationException;

public abstract class QueryBuilder<E> {
    private final Class<E> entity;
    private final Map<String, AssociationInfo> association = new LinkedHashMap<>();

    public QueryBuilder(Class<E> entity) {
        this.entity = entity;
    }

    public QueryBuilder<E> associateWith(Class<?> type) throws AssociationException {
        return withAssociation(type, false);
    }

    public QueryBuilder<E> composeWith(Class<?> type) throws AssociationException {
        return withAssociation(type, true);
    }

    private QueryBuilder<E> withAssociation(Class<?> type, boolean required) throws AssociationException {
        var info = new AssociationInfo(entity, type, required);

        if (!info.hydrateViaSetter() && !info.hydrateViaConstructor() && !info.hydrateViaField()) {
            throw new AssociationException(
                entity.getSimpleName() + "." + info.getFieldName()
                + " is final with no constructor/setter — cannot be hydrated");
        }

        if (association.putIfAbsent(type.getName(), info) != null) {
            throw new AssociationException(
                "Association with " + type.getSimpleName() + " declared twice on " + entity.getSimpleName());
        }
        
        return this;
    }

    /**
     * Returns the association metadata for {@code associated}, or {@code null}
     * if none was declared. The concrete broker uses this in {@code retrieve()}
     * to:
     *
     *   1. choose JOIN kind:   isRequired() ? INNER : LEFT
     *   2. choose target field: getFieldName()
     *   3. choose hydration:    hydrateViaSetter() / hydrateViaConstructor() / hydrateViaField()
     *
     * If none of the hydrateVia* predicates is true, the broker must fail at
     * retrieve() time with a clear message — the POJO cannot accept the joined
     * value and continuing would silently drop data.
     */
    public AssociationInfo getAssociation(Class<?> associated) { 
        return association.get(associated.getName()); 
    }

    public abstract Collection<E> retrieve();
}
