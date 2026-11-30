package com.ethlo.dachs.jpa;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.orm.jpa.JpaTransactionManager;

import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.TransactionListener;

class TransactionManagerVerifierTest
{
    private final DefaultListableBeanFactory beanFactory = new DefaultListableBeanFactory();

    @Test
    void listenersWithoutNotifyingTransactionManagerFailStartup()
    {
        beanFactory.registerSingleton("listener", new EntityChangeSetListener() {});
        beanFactory.registerSingleton("transactionManager", new JpaTransactionManager());

        assertThatThrownBy(() -> new TransactionManagerVerifier(beanFactory, null).afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("no NotifyingJpaTransactionManager");
    }

    @Test
    void transactionListenerAloneIsEnoughToRequireTheCheck()
    {
        beanFactory.registerSingleton("listener", mock(TransactionListener.class));

        assertThatThrownBy(() -> new TransactionManagerVerifier(beanFactory, "fail").afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void defaultNamedTransactionManagerMustBeTheNotifyingOne()
    {
        beanFactory.registerSingleton("listener", new EntityChangeSetListener() {});
        beanFactory.registerSingleton("transactionManager", new JpaTransactionManager());
        beanFactory.registerSingleton("dachsTransactionManager", new NotifyingJpaTransactionManager(mock(InternalEntityListener.class)));

        assertThatThrownBy(() -> new TransactionManagerVerifier(beanFactory, "fail").afterSingletonsInstantiated())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("'transactionManager'");
    }

    @Test
    void notifyingTransactionManagerPasses()
    {
        beanFactory.registerSingleton("listener", new EntityChangeSetListener() {});
        beanFactory.registerSingleton("myTransactionManager", new NotifyingJpaTransactionManager(mock(InternalEntityListener.class)));

        assertThatCode(() -> new TransactionManagerVerifier(beanFactory, "fail").afterSingletonsInstantiated()).doesNotThrowAnyException();
    }

    @Test
    void warnAndOffModesDoNotFail()
    {
        beanFactory.registerSingleton("listener", new EntityChangeSetListener() {});
        beanFactory.registerSingleton("transactionManager", new JpaTransactionManager());

        assertThatCode(() -> new TransactionManagerVerifier(beanFactory, "warn").afterSingletonsInstantiated()).doesNotThrowAnyException();
        assertThatCode(() -> new TransactionManagerVerifier(beanFactory, "off").afterSingletonsInstantiated()).doesNotThrowAnyException();
    }

    @Test
    void noTransactionalListenersMeansNothingToCheck()
    {
        beanFactory.registerSingleton("transactionManager", new JpaTransactionManager());

        assertThatCode(() -> new TransactionManagerVerifier(beanFactory, "fail").afterSingletonsInstantiated()).doesNotThrowAnyException();
    }
}
