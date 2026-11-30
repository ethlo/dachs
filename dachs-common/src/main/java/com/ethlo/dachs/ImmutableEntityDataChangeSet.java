package com.ethlo.dachs;

import java.util.Collection;
import java.util.List;

/**
 * The change set handed to listeners. It cannot be modified, so one listener cannot change what another receives.
 */
@EntityListenerIgnore
final class ImmutableEntityDataChangeSet implements EntityDataChangeSet
{
    static final ImmutableEntityDataChangeSet EMPTY = new ImmutableEntityDataChangeSet(List.of(), List.of(), List.of());

    private final List<EntityDataChange> created;
    private final List<EntityDataChange> updated;
    private final List<EntityDataChange> deleted;

    ImmutableEntityDataChangeSet(Collection<? extends EntityDataChange> created, Collection<? extends EntityDataChange> updated, Collection<? extends EntityDataChange> deleted)
    {
        this.created = List.copyOf(created);
        this.updated = List.copyOf(updated);
        this.deleted = List.copyOf(deleted);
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
    public boolean isEmpty()
    {
        return created.isEmpty() && updated.isEmpty() && deleted.isEmpty();
    }

    @Override
    public boolean equals(Object obj)
    {
        return obj instanceof ImmutableEntityDataChangeSet other
                && created.equals(other.created)
                && updated.equals(other.updated)
                && deleted.equals(other.deleted);
    }

    @Override
    public int hashCode()
    {
        return 31 * (31 * created.hashCode() + updated.hashCode()) + deleted.hashCode();
    }

    @Override
    public String toString()
    {
        return "ChangeSet [" + created.size() + " created=" + created + ", " + updated.size() + " updated=" + updated + ", " + deleted.size() + " deleted=" + deleted + "]";
    }
}
