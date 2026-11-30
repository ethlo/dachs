package com.ethlo.dachs.hibernate.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicInteger;

import org.hibernate.event.spi.PostInsertEvent;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.hibernate.HibernateEntityEventListener;
import com.ethlo.dachs.jpa.NotifyingJpaTransactionManager;
import com.ethlo.dachs.test.model.Customer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Application-provided beans take precedence over the auto-configured ones, and are still wired into Hibernate.
 */
@SpringBootTest(classes = {HibernateCfg.class, CustomBeansHibernateTest.CustomBeans.class})
public class CustomBeansHibernateTest
{
    @Autowired
    private ApplicationContext context;

    @PersistenceContext
    private EntityManager em;

    @Autowired
    private NotifyingJpaTransactionManager myTransactionManager;

    @Autowired
    private CountingListener countingListener;

    @Test
    public void customListenerIsRegisteredWithHibernate()
    {
        assertThat(context.getBeansOfType(HibernateEntityEventListener.class)).containsOnlyKeys("countingListener");

        // Spring Data repositories look the transaction manager up by the name "transactionManager", so use it directly
        new TransactionTemplate(myTransactionManager).executeWithoutResult(t -> em.persist(new Customer("Tony", "Almeida")));
        assertThat(countingListener.inserts.get()).isEqualTo(1);
    }

    @Test
    public void customTransactionManagerIsNotDuplicated()
    {
        assertThat(context.getBeansOfType(TransactionManager.class)).containsOnlyKeys("myTransactionManager");
    }

    @TestConfiguration
    static class CustomBeans
    {
        @Bean
        public CountingListener countingListener(InternalEntityListener internalEntityListener)
        {
            return new CountingListener(internalEntityListener);
        }

        @Bean
        public NotifyingJpaTransactionManager myTransactionManager(InternalEntityListener internalEntityListener)
        {
            return new NotifyingJpaTransactionManager(internalEntityListener);
        }
    }

    static class CountingListener extends HibernateEntityEventListener
    {
        private final AtomicInteger inserts = new AtomicInteger();

        CountingListener(InternalEntityListener listener)
        {
            super(listener);
        }

        @Override
        public void onPostInsert(PostInsertEvent event)
        {
            inserts.incrementAndGet();
            super.onPostInsert(event);
        }
    }
}
