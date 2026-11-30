package com.ethlo.dachs.hibernate;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

import org.hibernate.event.spi.PostDeleteEvent;
import org.hibernate.event.spi.PostDeleteEventListener;
import org.hibernate.event.spi.PostInsertEvent;
import org.hibernate.event.spi.PostInsertEventListener;
import org.hibernate.event.spi.PostUpdateEvent;
import org.hibernate.event.spi.PostUpdateEventListener;
import org.hibernate.event.spi.PreDeleteEvent;
import org.hibernate.event.spi.PreDeleteEventListener;
import org.hibernate.event.spi.PreInsertEvent;
import org.hibernate.event.spi.PreInsertEventListener;
import org.hibernate.event.spi.PreUpdateEvent;
import org.hibernate.event.spi.PreUpdateEventListener;
import org.hibernate.persister.entity.EntityPersister;
import org.springframework.util.ReflectionUtils;

import com.ethlo.dachs.EntityDataChange;
import com.ethlo.dachs.EntityDataChangeImpl;
import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.PropertyChange;
import com.ethlo.dachs.jpa.EntityUtil;

/**
 * Translates Hibernate's entity lifecycle events into Dachs entity changes and passes them on to the
 * {@link InternalEntityListener}.
 */
public class HibernateEntityEventListener implements
        PreInsertEventListener, PostInsertEventListener,
        PreUpdateEventListener, PostUpdateEventListener,
        PreDeleteEventListener, PostDeleteEventListener
{
    private final InternalEntityListener listener;
    private final Predicate<Object> entityFilter;
    private final Predicate<Field> fieldFilter;
    private final EntityUtil entityUtil = new EntityUtil();

    public HibernateEntityEventListener(InternalEntityListener listener)
    {
        this.listener = listener;
        this.entityFilter = listener.entityFilter();
        this.fieldFilter = listener.fieldFilter();
    }

    @Override
    public boolean onPreInsert(PreInsertEvent event)
    {
        listener.preCreate(allProperties(event.getId(), event.getEntity(), false));
        return false;
    }

    @Override
    public void onPostInsert(PostInsertEvent event)
    {
        listener.created(allProperties(event.getId(), event.getEntity(), false));
    }

    @Override
    public boolean onPreUpdate(PreUpdateEvent event)
    {
        final Object entity = event.getEntity();
        if (entityFilter.test(entity))
        {
            final Collection<PropertyChange<?>> changes = modifiedProperties(entity, event.getPersister(), null, event.getOldState(), event.getState());
            listener.preUpdate(new EntityDataChangeImpl(toSerializable(event.getId()), entity, changes));
        }
        return false;
    }

    @Override
    public void onPostUpdate(PostUpdateEvent event)
    {
        final Object entity = event.getEntity();
        if (entityFilter.test(entity))
        {
            final Collection<PropertyChange<?>> changes = modifiedProperties(entity, event.getPersister(), event.getDirtyProperties(), event.getOldState(), event.getState());
            listener.updated(new EntityDataChangeImpl(toSerializable(event.getId()), entity, changes));
        }
    }

    @Override
    public boolean onPreDelete(PreDeleteEvent event)
    {
        listener.preDelete(allProperties(event.getId(), event.getEntity(), true));
        return false;
    }

    @Override
    public void onPostDelete(PostDeleteEvent event)
    {
        listener.deleted(allProperties(event.getId(), event.getEntity(), true));
    }

    @Override
    public boolean requiresPostCommitHandling(EntityPersister persister)
    {
        return false;
    }

    private EntityDataChange allProperties(Object id, Object entity, boolean deleted)
    {
        return new EntityDataChangeImpl(toSerializable(id), entity, entityUtil.extractEntityProperties(entity, deleted, entityFilter, fieldFilter));
    }

    private Collection<PropertyChange<?>> modifiedProperties(Object entity, EntityPersister persister, int[] dirtyProperties, Object[] oldState, Object[] state)
    {
        final String[] propertyNames = persister.getPropertyNames();
        final List<PropertyChange<?>> changes = new ArrayList<>();
        final int[] candidates = dirtyProperties != null ? dirtyProperties : allIndexes(propertyNames.length);
        for (int i : candidates)
        {
            final String propertyName = propertyNames[i];
            final Field field = ReflectionUtils.findField(entity.getClass(), propertyName);
            if (field != null && !fieldFilter.test(field))
            {
                continue;
            }

            // A property-access mapping may have no field with the property's name; fall back to Hibernate's type
            final Class<?> propertyType = field != null ? field.getType() : persister.getPropertyTypes()[i].getReturnedClass();
            final Object oldValue = oldState != null ? oldState[i] : null;
            final Object newValue = state[i];
            entityUtil.extractSingle(propertyName, propertyType, oldValue, newValue, changes);
        }
        return changes;
    }

    private static int[] allIndexes(int length)
    {
        final int[] retVal = new int[length];
        for (int i = 0; i < length; i++)
        {
            retVal[i] = i;
        }
        return retVal;
    }

    private static Serializable toSerializable(Object id)
    {
        return (Serializable) id;
    }
}
