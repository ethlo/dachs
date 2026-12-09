package com.ethlo.dachs.jpa;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionSystemException;
import org.springframework.transaction.support.TransactionTemplate;

import com.ethlo.dachs.internal.InternalEntityListener;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.PersistenceException;
import jakarta.persistence.RollbackException;

class NotifyingJpaTransactionManagerTest
{
    private final InternalEntityListener listener = mock(InternalEntityListener.class);
    private final EntityTransaction entityTransaction = mock(EntityTransaction.class);
    private NotifyingJpaTransactionManager txnManager;

    @BeforeEach
    void setUp()
    {
        final EntityManagerFactory emf = mock(EntityManagerFactory.class);
        final EntityManager em = mock(EntityManager.class);
        when(emf.createEntityManager()).thenReturn(em);
        when(em.getTransaction()).thenReturn(entityTransaction);
        when(em.isOpen()).thenReturn(true);

        txnManager = new NotifyingJpaTransactionManager(listener);
        txnManager.setEntityManagerFactory(emf);
        txnManager.afterPropertiesSet();
    }

    @Test
    void commitRolledBackByProviderIsReportedAsRollback()
    {
        doThrow(new RollbackException("rolled back")).when(entityTransaction).commit();

        assertThatThrownBy(() -> new TransactionTemplate(txnManager).executeWithoutResult(t -> {}))
                .isInstanceOf(TransactionSystemException.class);

        verify(listener).beforeCommit(any());
        verify(listener, times(1)).rollback(any());
        verify(listener, never()).afterCommit(any());
        verify(listener).cleanup(any());
    }

    @Test
    void otherCommitFailuresAreReportedAsRollbackOnce()
    {
        when(entityTransaction.isActive()).thenReturn(true);
        doThrow(new PersistenceException("failed")).when(entityTransaction).commit();

        assertThatThrownBy(() -> new TransactionTemplate(txnManager).executeWithoutResult(t -> {}))
                .isInstanceOf(RuntimeException.class);

        verify(listener, times(1)).rollback(any());
        verify(listener, never()).afterCommit(any());
    }

    @Test
    void failureAfterCommitDoesNotReachTheCaller()
    {
        doThrow(new IllegalStateException("listener failed")).when(listener).afterCommit(any());

        new TransactionTemplate(txnManager).executeWithoutResult(t -> {});

        verify(listener).afterCommit(any());
        verify(listener).cleanup(any());
    }
}
