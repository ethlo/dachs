package com.ethlo.dachs.jpa;

import java.io.Serializable;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import jakarta.persistence.Entity;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PersistenceUnitUtil;
import jakarta.persistence.metamodel.Attribute;

import com.ethlo.dachs.EntityDataChange;
import com.ethlo.dachs.EntityDataChangeImpl;
import com.ethlo.dachs.PropertyChange;

public class IdentityUtil
{
    private final PersistenceUnitUtil persistenceUnitUtil;
    
    public IdentityUtil(PersistenceUnitUtil persistenceUnitUtil)
    {
        this.persistenceUnitUtil = persistenceUnitUtil;
    }
    
    /**
     * Converts all the entities in the graph to simply contain their primary key. This is useful for logging and auditing as it 
     * avoids potential cycles in the graph. The converted changes hold ids where the attribute type is an entity, so their
     * typed {@link Attribute} lookups throw {@link UnsupportedOperationException}; use the {@code String} overloads instead.
     * 
     * @param list
     * @return
     */
    public Collection<EntityDataChange> toIdentityReferences(Collection<EntityDataChange> list)
    {
        return list.stream().map((entityData)->
                new IdentityReferenceDataChange(entityData.getId(), entityData.getEntity(), entityData.getPropertyChanges().stream().map(this::transform).collect(Collectors.toList()), propertyName -> toIdentityReference(entityData.getPreviousValue(propertyName)))).collect(Collectors.toList());
    }    

    private Object toIdentityReference(Object value)
    {
        return value != null ? transform(value.getClass(), value) : null;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private <T> Object transform(Class<T> type, Object object)
    {
        if (Collection.class.isAssignableFrom(type))
        {
            return handleCollection((Collection<?>)object);
        }
        else if (Map.class.isAssignableFrom(type))
        {
            return handleMap((Map) object);
        }
        else if (isEntity(type))
        {
            return object != null ? getId(object) : null;
        }
        return object; 
    }
    
    @SuppressWarnings({ "unchecked", "rawtypes" })
    private <T> PropertyChange<T> transform(PropertyChange<T> change)
    {
        final Class<?> type = change.getPropertyType();
        if (Collection.class.isAssignableFrom(type))
        {
            final Object oldRefColl = transform(type, change.getOldValue());
            final Object newRefColl = transform(type, change.getNewValue());
            return new PropertyChange(change.getPropertyName(), change.getPropertyType(), oldRefColl, newRefColl);
        }
        else if (Map.class.isAssignableFrom(type))
        {
            final Object oldRefColl = transform(type, change.getOldValue());
            final Object newRefColl = transform(type, change.getNewValue());
            return new PropertyChange(change.getPropertyName(), change.getPropertyType(), oldRefColl, newRefColl);
        }
        else if (isEntity(type))
        {
            final Serializable newId = change.getNewValue() != null ? getId(change.getNewValue()) : null;
            final Serializable oldId = change.getOldValue() != null ? getId(change.getOldValue()) : null;
            return new PropertyChange(change.getPropertyName(), change.getPropertyType(), oldId, newId);
        }
        return change; 
    }
    
    private Collection<?> handleCollection(Collection<?> coll)
    {
        if (coll == null)
        {
            return null;
        }
        final List<Object> tmp = new LinkedList<>();
        coll.forEach(e -> tmp.add(e != null ? transform(e.getClass(), e) : null));
        return tmp;
    }
    
    private Map<?,?> handleMap(Map<Object,Object> map)
    {
        if (map == null)
        {
            return null;
        }
        final Map<Object, Object> tmp = new LinkedHashMap<>();
        map.forEach((key, value) -> tmp.put(key, value != null ? transform(value.getClass(), value) : null));
        return tmp;
    }

    private boolean isEntity(Class<?> type)
    {
        return type.getAnnotation(Entity.class) != null 
           || type.getAnnotation(MappedSuperclass.class) != null;
    }
    
    private Serializable getId(Object entity)
    {
        return (Serializable) persistenceUnitUtil.getIdentifier(entity);
    }

    /**
     * Wraps an {@link EntityDataChangeImpl} (which is final) and refuses typed lookups, as the values are ids.
     */
    private static final class IdentityReferenceDataChange implements EntityDataChange
    {
        private static final String MESSAGE = "Changes converted to identity references hold ids instead of entities, so they cannot be read as the attribute type. Use the String overload for property '%s'";

        private final EntityDataChangeImpl delegate;

        IdentityReferenceDataChange(Serializable id, Object entity, Collection<PropertyChange<?>> properties, Function<String, Object> previousValueReader)
        {
            this.delegate = new EntityDataChangeImpl(id, entity, properties, previousValueReader);
        }

        @Override
        public Serializable getId()
        {
            return delegate.getId();
        }

        @Override
        public Object getEntity()
        {
            return delegate.getEntity();
        }

        @Override
        public Collection<PropertyChange<?>> getPropertyChanges()
        {
            return delegate.getPropertyChanges();
        }

        @Override
        public Optional<PropertyChange<?>> getPropertyChange(String propertyName)
        {
            return delegate.getPropertyChange(propertyName);
        }

        @Override
        public Object getPreviousValue(String propertyName)
        {
            return delegate.getPreviousValue(propertyName);
        }

        @Override
        public <T> Optional<PropertyChange<T>> getPropertyChange(Attribute<?, T> attribute)
        {
            throw new UnsupportedOperationException(String.format(MESSAGE, attribute.getName()));
        }

        @Override
        public <T> T getPreviousValue(Attribute<?, T> attribute)
        {
            throw new UnsupportedOperationException(String.format(MESSAGE, attribute.getName()));
        }

        @Override
        public boolean equals(Object obj)
        {
            return obj instanceof IdentityReferenceDataChange other && delegate.equals(other.delegate);
        }

        @Override
        public int hashCode()
        {
            return delegate.hashCode();
        }

        @Override
        public String toString()
        {
            return delegate.toString();
        }
    }
}
