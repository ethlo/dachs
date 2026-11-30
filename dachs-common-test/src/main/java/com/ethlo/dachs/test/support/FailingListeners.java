package com.ethlo.dachs.test.support;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.core.Ordered;

import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.EntityDataChangeSet;
import com.ethlo.dachs.TransactionListener;

/**
 * Listeners that throw on demand. They run before the other test listeners, so a failure that is not contained
 * would stop the later listeners from being called.
 */
public final class FailingListeners
{
    private final AtomicBoolean failPostDataChanged = new AtomicBoolean();
    private final AtomicBoolean failTransactionListener = new AtomicBoolean();
    private final AtomicReference<Runnable> preDataChangedAction = new AtomicReference<>();
    private final AtomicInteger afterRollbackCalls = new AtomicInteger();

    public void failPostDataChanged(boolean fail)
    {
        failPostDataChanged.set(fail);
    }

    public void failTransactionListener(boolean fail)
    {
        failTransactionListener.set(fail);
    }

    /**
     * Runs the action (once) inside the next {@code preDataChanged} call, for example to make the commit itself fail.
     */
    public void onPreDataChanged(Runnable action)
    {
        preDataChangedAction.set(action);
    }

    public int getAfterRollbackCalls()
    {
        return afterRollbackCalls.get();
    }

    public void reset()
    {
        failPostDataChanged.set(false);
        failTransactionListener.set(false);
        preDataChangedAction.set(null);
        afterRollbackCalls.set(0);
    }

    public EntityChangeSetListener changeSetListener()
    {
        return new FailingChangeSetListener();
    }

    public TransactionListener transactionListener()
    {
        return new FailingTransactionListener();
    }

    private final class FailingChangeSetListener implements EntityChangeSetListener, Ordered
    {
        @Override
        public void preDataChanged(EntityDataChangeSet changeset)
        {
            final Runnable action = preDataChangedAction.getAndSet(null);
            if (action != null)
            {
                action.run();
            }
        }

        @Override
        public void postDataChanged(EntityDataChangeSet changeset)
        {
            if (failPostDataChanged.get())
            {
                throw new IllegalStateException("Simulated failure in postDataChanged");
            }
        }

        @Override
        public int getOrder()
        {
            return Ordered.HIGHEST_PRECEDENCE;
        }
    }

    private final class FailingTransactionListener implements TransactionListener, Ordered
    {
        @Override
        public void afterRollback(Object txn)
        {
            afterRollbackCalls.incrementAndGet();
            fail("afterRollback");
        }

        @Override
        public void afterCommit(Object txn)
        {
            fail("afterCommit");
        }

        @Override
        public void afterComplete(Object txn)
        {
            fail("afterComplete");
        }

        private void fail(String callback)
        {
            if (failTransactionListener.get())
            {
                throw new IllegalStateException("Simulated failure in TransactionListener." + callback);
            }
        }

        @Override
        public int getOrder()
        {
            return Ordered.HIGHEST_PRECEDENCE;
        }
    }
}
