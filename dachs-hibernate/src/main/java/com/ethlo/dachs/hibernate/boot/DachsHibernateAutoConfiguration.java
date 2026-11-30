package com.ethlo.dachs.hibernate.boot;

import java.lang.reflect.Modifier;
import java.util.List;

import org.hibernate.SessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.transaction.autoconfigure.TransactionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.util.function.SingletonSupplier;

import com.ethlo.dachs.EntityChangeListener;
import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.EntityListenerIgnore;
import com.ethlo.dachs.InternalEntityListener;
import com.ethlo.dachs.TransactionListener;
import com.ethlo.dachs.hibernate.HibernateEntityEventListener;
import com.ethlo.dachs.hibernate.HibernateEventListenerRegistrar;
import com.ethlo.dachs.hibernate.HibernateLazyIdExtractor;
import com.ethlo.dachs.jpa.DefaultInternalEntityListener;
import com.ethlo.dachs.jpa.NotifyingJpaTransactionManager;
import jakarta.persistence.EntityManagerFactory;

/**
 * Wires Dachs into Hibernate ORM. Active whenever Hibernate is on the classpath, unless
 * {@code com.ethlo.dachs.hibernate.enabled=false}.
 */
@AutoConfiguration(
        before = TransactionAutoConfiguration.class,
        beforeName = "org.springframework.boot.hibernate.autoconfigure.HibernateJpaAutoConfiguration")
@ConditionalOnClass(SessionFactory.class)
@ConditionalOnProperty(name = "com.ethlo.dachs.hibernate.enabled", havingValue = "true", matchIfMissing = true)
public class DachsHibernateAutoConfiguration
{
    private static final Logger logger = LoggerFactory.getLogger(DachsHibernateAutoConfiguration.class);

    @Value("${com.ethlo.dachs.hibernate.explicit-flush:true}")
    private boolean forceFlush;

    @ConditionalOnMissingBean(value = NotifyingJpaTransactionManager.class)
    @Bean
    public static NotifyingJpaTransactionManager transactionManager(InternalEntityListener internalEntityListener)
    {
        return new NotifyingJpaTransactionManager(internalEntityListener);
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
                .fieldFilter(field ->
                        !Modifier.isStatic(field.getModifiers())
                                && field.getAnnotation(EntityListenerIgnore.class) == null)
                .setFlush(forceFlush);
    }

    @ConditionalOnMissingBean(value = HibernateEntityEventListener.class)
    @Bean
    public HibernateEntityEventListener hibernateEntityEventListener(EntityManagerFactory emf, InternalEntityListener internalEntityListener)
    {
        return HibernateEventListenerRegistrar.register(emf, internalEntityListener);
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
