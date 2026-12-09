package com.ethlo.dachs;

import java.lang.reflect.Field;
import java.util.AbstractMap;
import java.util.Collection;
import java.util.ArrayList;
import java.util.List;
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
        return EntityDataChangeSet.of(filter(changeset.getCreated()), filter(changeset.getUpdated()), filter(changeset.getDeleted()));
    }

    private List<EntityDataChange> filter(Collection<EntityDataChange> changes)
    {
        final List<EntityDataChange> kept = new ArrayList<>(changes.size());
        for (EntityDataChange change : changes)
        {
            final Object entity = change.getEntity();
            if (entityFilter != null && !entityFilter.test(entity))
            {
                continue;
            }

            final List<PropertyChange<?>> keptProperties = new ArrayList<>();
            for (PropertyChange<?> propChange : change.getPropertyChanges())
            {
                final Field field = ReflectionUtil.findField(entity.getClass(), propChange.getPropertyName());
                if (field == null || fieldFilter == null || fieldFilter.test(new AbstractMap.SimpleEntry<>(field, propChange)))
                {
                    keptProperties.add(propChange);
                }
            }
            kept.add(new EntityDataChangeImpl(change.getId(), entity, keptProperties));
        }
        return kept;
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