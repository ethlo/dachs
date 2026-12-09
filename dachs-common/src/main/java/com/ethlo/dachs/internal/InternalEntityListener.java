package com.ethlo.dachs.internal;

import java.lang.reflect.Field;
import java.util.Iterator;
import java.util.function.Predicate;

import com.ethlo.dachs.EntityDataChange;

/**
 * Listener used for bridging events from the persistence framework implementation to Dachs.
 * <p>
 * This is not part of the public API: it can change in any release. Application code listens with
 * {@link com.ethlo.dachs.EntityChangeListener}, {@link com.ethlo.dachs.EntityChangeSetListener} or
 * {@link com.ethlo.dachs.TransactionListener}.
 */
public interface InternalEntityListener
{
	void preCreate(EntityDataChange entityData);

	void preUpdate(EntityDataChange entityData);
	
	void preDelete(EntityDataChange entityData);
	
	void created(EntityDataChange entityData);

	void updated(EntityDataChange entityData);
	
	void deleted(EntityDataChange entityData);
	
	Predicate<Field> fieldFilter();
	
	Predicate<Object> entityFilter();

    void postFlush(Iterator<Object> entities);

    void beforeCommit(Object txn);

    void afterCommit(Object txn);

    void cleanup(Object txn);

	void rollback(Object txn);
}