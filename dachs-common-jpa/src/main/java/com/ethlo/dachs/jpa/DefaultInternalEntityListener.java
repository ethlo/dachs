package com.ethlo.dachs.jpa;

import java.io.Serializable;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.Assert;
import org.springframework.util.ReflectionUtils;

import com.ethlo.dachs.EntityChangeListener;
import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.EntityDataChange;
import com.ethlo.dachs.EntityDataChangeSet;
import com.ethlo.dachs.EntityDataChangeImpl;
import com.ethlo.dachs.EntityListenerIgnore;
import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.LazyIdExtractor;
import com.ethlo.dachs.MutableEntityDataChangeSet;
import com.ethlo.dachs.PropertyChange;
import com.ethlo.dachs.TransactionListener;
import com.ethlo.dachs.util.ReflectionUtil;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.IdClass;

/**
 * Caches entity changes until the transaction commits, or discards them in case of a roll-back.
 * <p>
 * Pending changes belong to the Spring-managed transaction that made them. They are kept in a
 * {@link TransactionSynchronization} registered with that transaction, so they are suspended and resumed with it
 * ({@code PROPAGATION_REQUIRES_NEW}, {@code PROPAGATION_NOT_SUPPORTED}) and are always discarded when it completes.
 * Change sets are only published for transactions run by {@link NotifyingJpaTransactionManager}; changes made in a
 * transaction run by any other transaction manager, or outside a transaction with active synchronization, are
 * not published to {@link EntityChangeSetListener}s.
 * <p>
 * Callbacks that run after the database transaction has completed ({@link EntityChangeSetListener#postDataChanged},
 * {@link TransactionListener}, and the {@code rolledBack*} callbacks of {@link EntityChangeListener}) never
 * propagate exceptions: a failing listener is logged and the next listener is still called.
 * {@link EntityChangeSetListener#preDataChanged} runs before commit, so an exception there still aborts the
 * transaction.
 */
public class DefaultInternalEntityListener implements InternalEntityListener, Serializable
{
    private static final Logger logger = LoggerFactory.getLogger(DefaultInternalEntityListener.class);
    private final Supplier<Collection<EntityChangeSetListener>> entityChangeSetListeners;
    private final Supplier<Collection<EntityChangeListener>> entityChangeListeners;
    private final Supplier<Collection<TransactionListener>> transactionListeners;
    private final EntityManagerFactory emf;
    private Predicate<Object> entityFilter = x -> true;
    private Predicate<Field> fieldFilter = x -> true;
    private LazyIdExtractor lazyIdExtractor;
    private boolean flush = true;

    public DefaultInternalEntityListener(
            EntityManagerFactory emf,
            Supplier<? extends Collection<EntityChangeSetListener>> setListeners,
            Supplier<? extends Collection<EntityChangeListener>> listeners,
            Supplier<? extends Collection<TransactionListener>> transactionListeners)
    {
        this.emf = emf;

        this.entityChangeSetListeners =
                setListeners != null ? (Supplier) setListeners : Collections::emptyList;

        this.entityChangeListeners =
                listeners != null ? (Supplier) listeners : Collections::emptyList;

        this.transactionListeners =
                transactionListeners != null ? (Supplier) transactionListeners : Collections::emptyList;
    }

    public boolean getFlush()
    {
        return this.flush;
    }

    public DefaultInternalEntityListener setFlush(boolean flush)
    {
        this.flush = flush;
        return this;
    }

    public Predicate<Object> entityFilter()
    {
        return entityFilter;
    }

    public DefaultInternalEntityListener entityFilter(Predicate<Object> entityFilter)
    {
        this.entityFilter = entityFilter;
        return this;
    }

    public Predicate<Field> fieldFilter()
    {
        return fieldFilter;
    }

    public DefaultInternalEntityListener fieldFilter(Predicate<Field> fieldFilter)
    {
        this.fieldFilter = fieldFilter;
        return this;
    }

    @Override
    public void beforeCommit(Object txn)
    {
        if (shouldFlush())
        {
            final EntityManager txnEm = EntityManagerFactoryUtils.getTransactionalEntityManager(emf);
            if (txnEm != null)
            {
                txnEm.flush();
            }
        }

        final PendingChanges pending = currentPendingChanges();
        if (pending == null)
        {
            return;
        }

        final MutableEntityDataChangeSet cs = pending.pre;

        if (!cs.isEmpty())
        {
            lazySetId(cs);

            final EntityDataChangeSet published = cs.toUnmodifiable();
            for (EntityChangeSetListener listener : entityChangeSetListeners.get())
            {
                listener.preDataChanged(published);
            }
        }

        // Changes flushed from here on (for example by preDataChanged listeners) are only reported after commit
        pending.pre = new MutableEntityDataChangeSet();
    }

    protected boolean shouldFlush()
    {
        return flush;
    }

    protected EntityManagerFactory getEmf()
    {
        return emf;
    }

    @Override
    public void afterCommit(Object txn)
    {
        for (TransactionListener listener : transactionListeners.get())
        {
            safely(listener, "afterCommit", () -> listener.afterCommit(txn));
        }

        final PendingChanges pending = currentPendingChanges();
        if (pending == null)
        {
            return;
        }

        final MutableEntityDataChangeSet cs = pending.post;
        pending.discard();

        if (!cs.isEmpty())
        {
            try
            {
                lazySetId(cs);
            }
            catch (RuntimeException exc)
            {
                logger.error("Dachs could not resolve entity ids after commit; postDataChanged is not called for this transaction. The transaction outcome is not affected.", exc);
                return;
            }

            // The change set cannot be modified, so one listener cannot change what the others receive
            final EntityDataChangeSet published = cs.toUnmodifiable();
            for (EntityChangeSetListener listener : entityChangeSetListeners.get())
            {
                safely(listener, "postDataChanged", () -> listener.postDataChanged(published));
            }
        }
    }

    /**
     * Runs a callback that happens after the outcome of the transaction is final. Its failure must neither reach the
     * caller (who would believe committed data was lost, or see the real cause of a rollback replaced) nor stop
     * the remaining listeners from being called.
     */
    private static void safely(Object listener, String callback, Runnable action)
    {
        try
        {
            action.run();
        }
        catch (RuntimeException | Error exc)
        {
            if (exc instanceof VirtualMachineError)
            {
                throw (VirtualMachineError) exc;
            }
            logger.error("Dachs listener {} failed in {}. The transaction outcome is not affected.", listener.getClass().getName(), callback, exc);
        }
    }

    /**
     * Returns the pending changes of the current transaction, or {@code null} if there are none.
     */
    private PendingChanges currentPendingChanges()
    {
        if (!TransactionSynchronizationManager.isSynchronizationActive())
        {
            return null;
        }

        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations())
        {
            if (synchronization instanceof PendingChanges pending && pending.owner() == this)
            {
                return pending;
            }
        }
        return null;
    }

    /**
     * Returns the pending changes of the current transaction, creating them if needed, or {@code null} if there is
     * no transaction with active synchronization to attach them to.
     */
    private PendingChanges pendingChangesForWrite()
    {
        final PendingChanges existing = currentPendingChanges();
        if (existing != null)
        {
            return existing;
        }

        if (!TransactionSynchronizationManager.isSynchronizationActive())
        {
            logger.debug("Entity change outside a transaction with active synchronization; it will not be part of any change set");
            return null;
        }

        final PendingChanges created = new PendingChanges();
        TransactionSynchronizationManager.registerSynchronization(created);
        return created;
    }

    /**
     * The changes of one transaction that have not yet been published. Registered as a synchronization so Spring
     * suspends, resumes and discards it together with the transaction.
     */
    private final class PendingChanges implements TransactionSynchronization
    {
        private MutableEntityDataChangeSet pre = new MutableEntityDataChangeSet();
        private MutableEntityDataChangeSet post = new MutableEntityDataChangeSet();

        DefaultInternalEntityListener owner()
        {
            return DefaultInternalEntityListener.this;
        }

        void discard()
        {
            pre = new MutableEntityDataChangeSet();
            post = new MutableEntityDataChangeSet();
        }

        @Override
        public void afterCompletion(int status)
        {
            discard();
        }
    }

    private void lazySetId(MutableEntityDataChangeSet cs)
    {
        if (!cs.isEmpty())
        {
            doSetId(cs.getCreated(), false);
            removeDuplicates(cs.getCreated());

            doSetId(cs.getDeleted(), true);
            removeDuplicates(cs.getDeleted());

            mergeUpdates(cs.getUpdated());
        }
    }

    /**
     * An entity flushed several times in one transaction produces one update event per flush. Merges them into one
     * change per entity instance: each property keeps the old value from its first change and the new value from
     * its last, in the order the entity was first updated.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void mergeUpdates(Collection<EntityDataChange> updates)
    {
        if (updates.size() < 2)
        {
            return;
        }

        final Map<Object, List<EntityDataChange>> byEntity = new IdentityHashMap<>();
        final List<Object> order = new ArrayList<>();
        for (EntityDataChange change : updates)
        {
            byEntity.computeIfAbsent(change.getEntity(), e ->
            {
                order.add(e);
                return new ArrayList<>();
            }).add(change);
        }

        if (order.size() == updates.size())
        {
            return;
        }

        final List<EntityDataChange> merged = new ArrayList<>(order.size());
        for (Object entity : order)
        {
            final List<EntityDataChange> changes = byEntity.get(entity);
            if (changes.size() == 1)
            {
                merged.add(changes.get(0));
                continue;
            }

            final Map<String, PropertyChange<?>> properties = new LinkedHashMap<>();
            Serializable id = null;
            for (EntityDataChange change : changes)
            {
                id = change.getId() != null ? change.getId() : id;
                for (PropertyChange<?> pc : change.getPropertyChanges())
                {
                    properties.merge(pc.getPropertyName(), pc, (first, last) ->
                            new PropertyChange(first.getPropertyName(), first.getPropertyType(), first.getOldValue(), last.getNewValue()));
                }
            }
            merged.add(new EntityDataChangeImpl(id, entity, properties.values(), changes.get(0)::getPreviousValue));
        }

        updates.clear();
        updates.addAll(merged);
    }

    private void removeDuplicates(Collection<EntityDataChange> coll)
    {
        if (coll.size() > 1)
        {
            final Collection<EntityDataChange> tmp = new LinkedHashSet<>(coll);
            coll.clear();
            coll.addAll(tmp);
        }
    }

    private void doSetId(Collection<EntityDataChange> changeList, boolean deleted)
    {
        if (this.lazyIdExtractor != null)
        {
            replaceAll(changeList, change -> withId(change, change.getEntity(), deleted));
        }
    }

    private static void replaceAll(Collection<EntityDataChange> changeList, UnaryOperator<EntityDataChange> operator)
    {
        final List<EntityDataChange> replaced = new ArrayList<>(changeList.size());
        for (EntityDataChange change : changeList)
        {
            replaced.add(operator.apply(change));
        }
        changeList.clear();
        changeList.addAll(replaced);
    }

    /**
     * Returns the change with its id, and the id properties added when the change does not hold them yet.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private EntityDataChange withId(EntityDataChange change, Object entity, boolean deleted)
    {
        final Serializable id = change.getId() != null
                ? change.getId()
                : lazyIdExtractor.extractId(entity);

        final String[] propertyNames = lazyIdExtractor.extractIdPropertyNames(entity);
        Assert.notNull(propertyNames, "propertyNames cannot be null");

        final Map<Field, Object> idProperties = getIdProperties(propertyNames, id, entity);

        final List<PropertyChange<?>> properties = new ArrayList<>(change.getPropertyChanges());
        for (Entry<Field, Object> e : idProperties.entrySet())
        {
            final Field field = e.getKey();
            final Object idValue = e.getValue();
            if (field == null || idValue == null)
            {
                throw new IllegalArgumentException("Cannot resolve id property of " + entity.getClass().getName());
            }

            final String propName = field.getName();
            if (change.getPropertyChange(propName).isEmpty())
            {
                properties.add(new PropertyChange(propName, idValue.getClass(), deleted ? idValue : null, deleted ? null : idValue));
            }
        }

        return new EntityDataChangeImpl(id, entity, properties, change::getPreviousValue);
    }

    private Map<Field, Object> getIdProperties(String[] propertyNames, Serializable id, Object entity)
    {
        final IdClass idClassAnn = entity.getClass().getAnnotation(IdClass.class);
        final boolean isComposite = idClassAnn != null;

        if (!isComposite)
        {
            return Collections.singletonMap(
                    ReflectionUtils.findField(entity.getClass(), propertyNames[0]),
                    id
            );
        }
        else
        {
            final Map<Field, Object> retVal = new LinkedHashMap<>(propertyNames.length);
            final Class<?> entityIdClass = idClassAnn.value();

            ReflectionUtils.doWithFields(entityIdClass, (f) ->
                    {
                        if (!Modifier.isStatic(f.getModifiers()) && fieldFilter.test(f))
                        {
                            retVal.put(f, ReflectionUtil.get(entity, f.getName()));
                        }
                    }
            );

            return retVal;
        }
    }

    public DefaultInternalEntityListener setLazyIdExtractor(LazyIdExtractor lazyIdExtractor)
    {
        this.lazyIdExtractor = lazyIdExtractor;
        return this;
    }

    private boolean isIgnored(EntityDataChange entityData)
    {
        return entityData.getPropertyChanges().isEmpty()
                || entityData.getEntity().getClass().getAnnotation(EntityListenerIgnore.class) != null
                || !entityFilter.test(entityData.getEntity());
    }

    @Override
    public void preCreate(EntityDataChange entityData)
    {
        if (!isIgnored(entityData))
        {
            for (EntityChangeListener listener : entityChangeListeners.get())
            {
                listener.preCreate(entityData);
            }
        }
    }

    @Override
    public void preUpdate(EntityDataChange entityData)
    {
        if (!isIgnored(entityData))
        {
            for (EntityChangeListener listener : entityChangeListeners.get())
            {
                listener.preUpdate(entityData);
            }
        }
    }

    @Override
    public void preDelete(EntityDataChange entityData)
    {
        if (!isIgnored(entityData))
        {
            for (EntityChangeListener listener : entityChangeListeners.get())
            {
                listener.preDelete(entityData);
            }
        }
    }

    @Override
    public void created(EntityDataChange entityData)
    {
        if (isIgnored(entityData)) return;

        final PendingChanges pending = pendingChangesForWrite();
        if (pending != null)
        {
            pending.pre.getCreated().add(entityData);
            pending.post.getCreated().add(entityData);
        }

        for (EntityChangeListener listener : entityChangeListeners.get())
        {
            listener.created(entityData);
        }
    }

    @Override
    public void updated(EntityDataChange entityData)
    {
        if (isIgnored(entityData)) return;

        final PendingChanges pending = pendingChangesForWrite();
        if (pending != null)
        {
            pending.pre.getUpdated().add(entityData);
            pending.post.getUpdated().add(entityData);
        }

        for (EntityChangeListener listener : entityChangeListeners.get())
        {
            listener.updated(entityData);
        }
    }

    @Override
    public void deleted(EntityDataChange entityData)
    {
        if (isIgnored(entityData)) return;

        if (lazyIdExtractor != null)
        {
            entityData = withId(entityData, entityData.getEntity(), true);
        }

        final PendingChanges pending = pendingChangesForWrite();
        if (pending != null)
        {
            pending.pre.getDeleted().add(entityData);
            pending.post.getDeleted().add(entityData);
        }

        for (EntityChangeListener listener : entityChangeListeners.get())
        {
            listener.deleted(entityData);
        }
    }

    @Override
    public void postFlush(Iterator<Object> entities)
    {
        final Set<Object> flushed = Collections.newSetFromMap(new IdentityHashMap<>());
        entities.forEachRemaining(flushed::add);

        final PendingChanges pending = currentPendingChanges();
        if (pending != null)
        {
            setAutoIdsAfterFlush(pending.pre, flushed);
            setAutoIdsAfterFlush(pending.post, flushed);
        }
    }

    private void setAutoIdsAfterFlush(MutableEntityDataChangeSet cs, Collection<Object> flushed)
    {
        if (lazyIdExtractor == null)
        {
            return;
        }
        replaceAll(cs.getCreated(), ch -> flushed.contains(ch.getEntity()) ? withId(ch, ch.getEntity(), false) : ch);
    }

    @Override
    public void cleanup(Object txn)
    {
        for (TransactionListener listener : transactionListeners.get())
        {
            safely(listener, "afterComplete", () -> listener.afterComplete(txn));
        }
    }

    @Override
    public void rollback(Object txn)
    {
        for (TransactionListener listener : transactionListeners.get())
        {
            safely(listener, "afterRollback", () -> listener.afterRollback(txn));
        }

        final PendingChanges pending = currentPendingChanges();
        if (pending == null)
        {
            return;
        }

        // Everything this transaction changed, including changes already announced to preDataChanged when the
        // commit itself failed
        final MutableEntityDataChangeSet cs = pending.post;
        pending.discard();

        for (EntityChangeListener listener : entityChangeListeners.get())
        {
            for (EntityDataChange e : cs.getCreated())
                safely(listener, "rolledBackCreated", () -> listener.rolledBackCreated(e));

            for (EntityDataChange e : cs.getUpdated())
                safely(listener, "rolledBackUpdated", () -> listener.rolledBackUpdated(e));

            for (EntityDataChange e : cs.getDeleted())
                safely(listener, "rolledBackDeleted", () -> listener.rolledBackDeleted(e));
        }
    }
}