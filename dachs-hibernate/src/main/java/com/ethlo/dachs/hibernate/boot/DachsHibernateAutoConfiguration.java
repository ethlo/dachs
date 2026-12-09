package com.ethlo.dachs.hibernate.boot;

import java.util.List;

import javax.sql.DataSource;

import org.hibernate.SessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.TransactionManager;
import org.springframework.util.function.SingletonSupplier;

import com.ethlo.dachs.EntityChangeListener;
import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.TransactionListener;
import com.ethlo.dachs.hibernate.HibernateEntityEventListener;
import com.ethlo.dachs.hibernate.HibernateEventListenerRegistrar;
import com.ethlo.dachs.hibernate.HibernateLazyIdExtractor;
import com.ethlo.dachs.jpa.DefaultInternalEntityListener;
import com.ethlo.dachs.jpa.FieldFilters;
import com.ethlo.dachs.jpa.NotifyingJpaTransactionManager;
import com.ethlo.dachs.jpa.TransactionManagerVerifier;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * Wires Dachs into Hibernate ORM. Active under the same conditions as Spring Boot's own Hibernate JPA
 * auto-configuration, unless {@code com.ethlo.dachs.hibernate.enabled=false}.
 * <p>
 * Backs off from installing its transaction manager if the application already defines one. Commit and rollback
 * notifications require that transaction manager to be a {@link NotifyingJpaTransactionManager}.
 */
@AutoConfiguration(
        before = TransactionAutoConfiguration.class,
        beforeName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration",
        afterName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
@ConditionalOnClass({SessionFactory.class, LocalContainerEntityManagerFactoryBean.class, EntityManager.class})
@ConditionalOnSingleCandidate(DataSource.class)
@ConditionalOnProperty(name = "com.ethlo.dachs.hibernate.enabled", havingValue = "true", matchIfMissing = true)
public class DachsHibernateAutoConfiguration
{
    private static final Logger logger = LoggerFactory.getLogger(DachsHibernateAutoConfiguration.class);

    @Value("${com.ethlo.dachs.hibernate.explicit-flush:true}")
    private boolean forceFlush;

    @ConditionalOnMissingBean(TransactionManager.class)
    @Bean
    public static NotifyingJpaTransactionManager transactionManager(InternalEntityListener internalEntityListener)
    {
        return new NotifyingJpaTransactionManager(internalEntityListener);
    }

    @Bean
    public static TransactionManagerVerifier dachsTransactionManagerVerifier(
            ListableBeanFactory beanFactory,
            @Value("${" + TransactionManagerVerifier.MODE_PROPERTY + ":fail}") String mode)
    {
        return new TransactionManagerVerifier(beanFactory, mode);
    }

    @ConditionalOnMissingBean(value = InternalEntityListener.class)
    @Bean
    public InternalEntityListener internalEntityListener(
            EntityManagerFactory emf,
            ObjectProvider<EntityChangeSetListener> changeSetListenersProvider,
            ObjectProvider<EntityChangeListener> listenersProvider,
            ObjectProvider<TransactionListener> transactionListenersProvider)
    {
        return new DefaultInternalEntityListener(
                emf,
                SingletonSupplier.of(() -> resolveAndLog(changeSetListenersProvider, "EntityChangeSetListener")),
                SingletonSupplier.of(() -> resolveAndLog(listenersProvider, "EntityChangeListener")),
                SingletonSupplier.of(() -> resolveAndLog(transactionListenersProvider, "TransactionListener"))
        )
                .setLazyIdExtractor(new HibernateLazyIdExtractor(emf))
                .fieldFilter(FieldFilters.persistentFields())
                .setFlush(forceFlush);
    }

    @ConditionalOnMissingBean(HibernateEntityEventListener.class)
    @Bean
    public HibernateEntityEventListener hibernateEntityEventListener(InternalEntityListener internalEntityListener)
    {
        return new HibernateEntityEventListener(internalEntityListener);
    }

    @Bean
    public HibernateEventListenerRegistrar hibernateEventListenerRegistrar(EntityManagerFactory emf, HibernateEntityEventListener listener)
    {
        return new HibernateEventListenerRegistrar(emf, listener);
    }

    private <T> List<T> resolveAndLog(ObjectProvider<T> provider, String listenerType)
    {
        final List<T> listeners = provider.orderedStream().toList();
        if (logger.isDebugEnabled())
        {
            logger.debug("Dachs lazy-resolved {} {}s: {}", listeners.size(), listenerType, listeners.stream().map(l -> l.getClass().getName()).toList());
        }
        return listeners;
    }
}
