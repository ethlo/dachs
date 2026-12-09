package com.ethlo.dachs;

import java.util.Collection;

/**
 * Holder for all data changes performed in a unit of work, like a transaction.
 * <p>
 * The change sets Dachs passes to listeners cannot be modified: every collection, including
 * {@link EntityDataChange#getPropertyChanges()}, throws {@link UnsupportedOperationException} on modification.
 * To pass on a reduced change set, build a new one with {@link #of(Collection, Collection, Collection)}.
 */
public interface EntityDataChangeSet
{
	/**
	 * Returns a list of all entities created
	 * @return a list of all entities created
	 */
	Collection<EntityDataChange> getCreated();

	/**
	 * Returns a list of all entities updated
	 * @return a list of all entities updated
	 */
	Collection<EntityDataChange> getUpdated();

	/**
	 * Returns a list of all entities deleted
	 * @return a list of all entities deleted
	 */
	Collection<EntityDataChange> getDeleted();
	
	boolean isEmpty();

	/**
	 * Returns an unmodifiable change set with the given changes
	 * @param created The created entities
	 * @param updated The updated entities
	 * @param deleted The deleted entities
	 * @return An unmodifiable change set
	 */
	static EntityDataChangeSet of(Collection<? extends EntityDataChange> created, Collection<? extends EntityDataChange> updated, Collection<? extends EntityDataChange> deleted)
	{
		return new ImmutableEntityDataChangeSet(created, updated, deleted);
	}

	/**
	 * Returns an unmodifiable copy of the given change set
	 * @param changeset The change set to copy
	 * @return An unmodifiable change set with the same changes
	 */
	static EntityDataChangeSet copyOf(EntityDataChangeSet changeset)
	{
		if (changeset instanceof ImmutableEntityDataChangeSet)
		{
			return changeset;
		}
		return of(changeset.getCreated(), changeset.getUpdated(), changeset.getDeleted());
	}

	/**
	 * Returns an empty, unmodifiable change set
	 * @return An empty change set
	 */
	static EntityDataChangeSet empty()
	{
		return ImmutableEntityDataChangeSet.EMPTY;
	}
}
