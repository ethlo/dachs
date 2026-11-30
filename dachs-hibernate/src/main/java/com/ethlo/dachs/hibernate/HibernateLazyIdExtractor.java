package com.ethlo.dachs.hibernate;

import java.io.Serializable;
import java.util.Set;

import org.hibernate.Hibernate;

import com.ethlo.dachs.LazyIdExtractor;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.persistence.metamodel.EntityType;
import jakarta.persistence.metamodel.SingularAttribute;

/**
 * As the IDs might be auto-generated, they are often not available until the database changes are flushed.
 * This class extracts the IDs, and the names of the ID properties, from the entity objects once they are available.
 */
public class HibernateLazyIdExtractor implements LazyIdExtractor
{
    private final EntityManagerFactory emf;
    private final PersistenceUnitUtil persistenceUnitUtil;

    public HibernateLazyIdExtractor(EntityManagerFactory emf)
    {
        this.emf = emf;
        this.persistenceUnitUtil = emf.getPersistenceUnitUtil();
    }

    @Override
    public Serializable extractId(Object entity)
    {
        return (Serializable) persistenceUnitUtil.getIdentifier(entity);
    }

    @Override
    public String[] extractIdPropertyNames(Object entity)
    {
        final EntityType<?> entityType = emf.getMetamodel().entity(Hibernate.getClassLazy(entity));
        if (entityType.hasSingleIdAttribute())
        {
            return new String[]{entityType.getId(entityType.getIdType().getJavaType()).getName()};
        }

        final Set<? extends SingularAttribute<?, ?>> idAttributes = entityType.getIdClassAttributes();
        return idAttributes.stream().map(SingularAttribute::getName).sorted().toArray(String[]::new);
    }
}
