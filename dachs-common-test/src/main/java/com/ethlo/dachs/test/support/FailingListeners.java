package com.ethlo.dachs.test.support;

import java.util.concurrent.atomic.AtomicBoolean;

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

    public void failPostDataChanged(boolean fail)
    {
        failPostDataChanged.set(fail);
    }

    public void failTransactionListener(boolean fail)
    {
        failTransactionListener.set(fail);
    }

    public void reset()
    {
        failPostDataChanged.set(false);
        failTransactionListener.set(false);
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
