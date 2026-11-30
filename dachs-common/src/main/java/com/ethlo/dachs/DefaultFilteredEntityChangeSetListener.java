package com.ethlo.dachs;

import java.lang.reflect.Field;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Predicate;

import com.ethlo.dachs.util.ReflectionUtil;

/**
 * Allows the specification of an entity and field filter for the change events.
 * <p>
 * The delegate receives a filtered copy; the change set passed in is never modified, so other listeners are not
 * affected by the filter.
 * <p>
 * The field filter is only applied to properties backed by a field of the same name. A property without such a
 * field (for example a property-access entity whose getter is named differently from its field) is kept, the
 * same way the vendor modules treat it.
 */
public class DefaultFilteredEntityChangeSetListener implements FilteredEntityChangeSetListener
{
    private final EntityChangeSetListener delegate;
    private final Predicate<Object> entityFilter;
    private final Predicate<Map.Entry<Field, PropertyChange<?>>> fieldFilter;
    
    public DefaultFilteredEntityChangeSetListener(EntityChangeSetListener delegate, Predicate<Object> entityFilter, Predicate<Entry<Field, PropertyChange<?>>> fieldFilter)
    {
        this.delegate = delegate;
        this.entityFilter = entityFilter;
        this.fieldFilter = fieldFilter;
    }

    private EntityDataChangeSet filter(EntityDataChangeSet changeset)
    {
        final EntityDataChangeSet copy = MutableEntityDataChangeSet.clone(changeset);
        filter(copy.getCreated());
        filter(copy.getUpdated());
        filter(copy.getDeleted());
        return copy;
    }

    private void filter(Collection<EntityDataChange> changes)
    {
        final Iterator<EntityDataChange> changesIter = changes.iterator();
        while (changesIter.hasNext())
        {
            final EntityDataChange change = changesIter.next();
            final Object entity = change.getEntity();
            if (entityFilter != null && !entityFilter.test(entity))
            {
                changesIter.remove();
            }
            else
            {
                final Iterator<PropertyChange<?>> propChangeIter = change.getPropertyChanges().iterator();
                while (propChangeIter.hasNext())
                { 
                    final PropertyChange<?> propChange = propChangeIter.next();
                    final String propName = propChange.getPropertyName();
                    final Field field = ReflectionUtil.findField(entity.getClass(), propName);
                    if (field != null && fieldFilter != null && !fieldFilter.test(new AbstractMap.SimpleEntry<>(field, propChange)))
                    {
                        propChangeIter.remove();
                    }
                }
            }
        }
    }

    @Override
    public Predicate<Entry<Field, PropertyChange<?>>> fieldFilter()
    {
        return this.fieldFilter;
    }

    @Override
    public Predicate<Object> entityFilter()
    {
        return entityFilter;
    }

    public void preDataChanged(EntityDataChangeSet changeset)
    {
        delegate.preDataChanged(filter(changeset));
    }

    public void postDataChanged(EntityDataChangeSet changeset)
    {
        delegate.postDataChanged(filter(changeset));
    }
}