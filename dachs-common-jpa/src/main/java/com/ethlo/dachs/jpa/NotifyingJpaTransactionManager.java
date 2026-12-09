package com.ethlo.dachs.jpa;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.util.Assert;

import com.ethlo.dachs.internal.InternalEntityListener;
import jakarta.persistence.RollbackException;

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
        try
        {
            super.doCommit(status);
        }
        catch (TransactionSystemException exc)
        {
            // The JPA provider rolled back instead of committing. Spring does not call doRollback for this (unless
            // rollbackOnCommitFailure is set), so notify here. Other commit failures reach doRollback through Spring.
            if (!isRollbackOnCommitFailure() && hasCause(exc, RollbackException.class))
            {
                afterCompletionCallback("rollback", () -> listener.rollback(status));
            }
            throw exc;
        }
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

    private static boolean hasCause(Throwable exc, Class<? extends Throwable> type)
    {
        for (Throwable t = exc; t != null; t = t.getCause() == t ? null : t.getCause())
        {
            if (type.isInstance(t))
            {
                return true;
            }
        }
        return false;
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
