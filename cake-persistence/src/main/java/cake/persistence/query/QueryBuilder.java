package cake.persistence.query;

import java.util.Collection;

import cake.persistence.exception.AssociationException;

public abstract class QueryBuilder<E> {
    private Class<E> entity;
    private AssociationInfo<E> association;

    public QueryBuilder(Class<E> entity) {
        this.entity = entity;
    }

    public QueryBuilder<E> associateWith(Class<?> type) throws AssociationException {
        this.association = new AssociationInfo<E>(entity, type, false);

        return this;
    }

    public QueryBuilder<E> composeWith(Class<?> type) throws AssociationException {
        this.association = new AssociationInfo<E>(entity, type, true);

        return this;
    }

    public AssociationInfo<E> getAssociation() { return association; }

    public abstract Collection<E> retrieve();
}
