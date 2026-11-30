package com.ethlo.dachs.jpa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.util.Assert;

import com.ethlo.dachs.InternalEntityListener;

/**
 * A {@link JpaTransactionManager} that notifies an {@link InternalEntityListener} before commit, after commit, after
 * rollback and after completion.
 * <p>
 * Only the before-commit notification can fail the transaction. Notifications after the database transaction has
 * completed are logged if they fail and never reach the caller, because the outcome is already final.
 */
public class NotifyingJpaTransactionManager extends JpaTransactionManager
{
    private static final Logger logger = LoggerFactory.getLogger(NotifyingJpaTransactionManager.class);

    private final InternalEntityListener listener;

    public NotifyingJpaTransactionManager(InternalEntityListener internalEntityListener)
    {
        Assert.notNull(internalEntityListener, "internalEntityListener cannot be null");
        this.listener = internalEntityListener;
    }

    @Override
    protected void doCommit(DefaultTransactionStatus status)
    {
        listener.beforeCommit(status);
        super.doCommit(status);
        afterCompletionCallback("afterCommit", () -> listener.afterCommit(status));
    }

    @Override
    protected void doCleanupAfterCompletion(Object transaction)
    {
        super.doCleanupAfterCompletion(transaction);
        afterCompletionCallback("cleanup", () -> listener.cleanup(transaction));
    }

    @Override
    protected void doRollback(final DefaultTransactionStatus status)
    {
        super.doRollback(status);
        afterCompletionCallback("rollback", () -> listener.rollback(status));
    }

    private void afterCompletionCallback(String callback, Runnable action)
    {
        try
        {
            action.run();
        }
        catch (RuntimeException exc)
        {
            logger.error("Dachs {} notification failed. The transaction outcome is not affected.", callback, exc);
        }
    }
}
