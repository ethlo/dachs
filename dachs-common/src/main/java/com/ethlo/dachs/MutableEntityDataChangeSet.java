package com.ethlo.dachs;

import java.util.ArrayList;
import java.util.Collection;

/**
 * A change set that can be modified, for collecting changes and for building change sets in tests. Listeners never
 * receive one of these; see {@link #toUnmodifiable()}.
 */
@EntityListenerIgnore
public class MutableEntityDataChangeSet implements EntityDataChangeSet
{
    private final Collection<EntityDataChange> created;
    private final Collection<EntityDataChange> updated;
    private final Collection<EntityDataChange> deleted;

    public MutableEntityDataChangeSet()
    {
        this.created = new ArrayList<>();
        this.updated = new ArrayList<>();
        this.deleted = new ArrayList<>();
    }

    /**
     * Returns an unmodifiable copy of this change set, as handed to listeners
     * @return An unmodifiable copy
     */
    public EntityDataChangeSet toUnmodifiable()
    {
        return EntityDataChangeSet.of(created, updated, deleted);
    }

    @Override
    public Collection<EntityDataChange> getCreated()
    {
        return created;
    }

    @Override
    public Collection<EntityDataChange> getUpdated()
    {
        return updated;
    }

    @Override
    public Collection<EntityDataChange> getDeleted()
    {
        return deleted;
    }

    @Override
    public String toString()
    {
        return "ChangeSet [" + created.size() + " created=" + created + ", " + updated.size() + " updated=" + updated + ", " + deleted.size() + " deleted=" + deleted + "]";
    }

    @Override
    public boolean isEmpty()
    {
        return created.isEmpty() && updated.isEmpty() && deleted.isEmpty();
    }
}
