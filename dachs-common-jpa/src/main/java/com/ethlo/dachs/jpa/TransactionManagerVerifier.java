package com.ethlo.dachs.jpa;

import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.transaction.PlatformTransactionManager;

import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.TransactionListener;

/**
 * Checks at startup that transactional listeners can actually be called.
 * <p>
 * {@link EntityChangeSetListener} and {@link TransactionListener} are only called for transactions run by a
 * {@link NotifyingJpaTransactionManager}. If the application registers such listeners but its transactions are run
 * by another transaction manager, the listeners would silently never be called. This check reports that at startup.
 */
public class TransactionManagerVerifier implements SmartInitializingSingleton
{
    /**
     * Property that selects what happens when the check fails: {@code fail} (the default) stops the application,
     * {@code warn} logs a warning, {@code off} skips the check.
     */
    public static final String MODE_PROPERTY = "com.ethlo.dachs.transaction-manager-check";

    static final String DEFAULT_TRANSACTION_MANAGER_NAME = "transactionManager";

    private static final Logger logger = LoggerFactory.getLogger(TransactionManagerVerifier.class);

    private final ListableBeanFactory beanFactory;
    private final Mode mode;

    public TransactionManagerVerifier(ListableBeanFactory beanFactory, String mode)
    {
        this.beanFactory = beanFactory;
        this.mode = Mode.parse(mode);
    }

    @Override
    public void afterSingletonsInstantiated()
    {
        if (mode == Mode.OFF)
        {
            return;
        }

        final boolean hasTransactionalListeners = beanFactory.getBeanNamesForType(EntityChangeSetListener.class, true, false).length > 0
                || beanFactory.getBeanNamesForType(TransactionListener.class, true, false).length > 0;
        if (!hasTransactionalListeners)
        {
            return;
        }

        final String problem = findProblem(beanFactory.getBeansOfType(PlatformTransactionManager.class, true, false));
        if (problem == null)
        {
            return;
        }

        final String message = "Dachs: " + problem + " EntityChangeSetListener and TransactionListener beans are only called for "
                + "transactions run by a NotifyingJpaTransactionManager. Define your transaction manager as a "
                + "NotifyingJpaTransactionManager, or set " + MODE_PROPERTY + "=warn (or off) if this is intended.";
        if (mode == Mode.FAIL)
        {
            throw new IllegalStateException(message);
        }
        logger.warn(message);
    }

    private static String findProblem(Map<String, PlatformTransactionManager> transactionManagers)
    {
        if (transactionManagers.values().stream().noneMatch(NotifyingJpaTransactionManager.class::isInstance))
        {
            return "no NotifyingJpaTransactionManager is defined (found: " + describe(transactionManagers) + ").";
        }

        final PlatformTransactionManager byDefaultName = transactionManagers.get(DEFAULT_TRANSACTION_MANAGER_NAME);
        if (byDefaultName != null && !(byDefaultName instanceof NotifyingJpaTransactionManager))
        {
            return "the bean named '" + DEFAULT_TRANSACTION_MANAGER_NAME + "', which Spring Data repositories use by default, is a "
                    + byDefaultName.getClass().getName() + ", not a NotifyingJpaTransactionManager.";
        }
        return null;
    }

    private static String describe(Map<String, PlatformTransactionManager> transactionManagers)
    {
        if (transactionManagers.isEmpty())
        {
            return "none";
        }
        final StringBuilder sb = new StringBuilder();
        transactionManagers.forEach((name, tm) -> sb.append(sb.length() > 0 ? ", " : "").append(name).append('=').append(tm.getClass().getName()));
        return sb.toString();
    }

    enum Mode
    {
        FAIL, WARN, OFF;

        static Mode parse(String value)
        {
            if (value == null || value.isBlank())
            {
                return FAIL;
            }
            return Mode.valueOf(value.trim().toUpperCase(Locale.ROOT));
        }
    }
}
