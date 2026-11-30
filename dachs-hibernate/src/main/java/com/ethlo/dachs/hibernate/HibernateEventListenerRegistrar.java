package com.ethlo.dachs.hibernate;

import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceException;

/**
 * Registers a {@link HibernateEntityEventListener} with the event listener registry of a Hibernate session factory.
 */
public final class HibernateEventListenerRegistrar
{
    private static final Logger logger = LoggerFactory.getLogger(HibernateEventListenerRegistrar.class);

    private final boolean registered;

    public HibernateEventListenerRegistrar(EntityManagerFactory emf, HibernateEntityEventListener listener)
    {
        this.registered = register(emf, listener);
    }

    /**
     * @return true if the listener was registered, false if the entity manager factory is not backed by Hibernate
     */
    public static boolean register(EntityManagerFactory emf, HibernateEntityEventListener listener)
    {
        final SessionFactoryImplementor sessionFactory;
        try
        {
            sessionFactory = emf.unwrap(SessionFactoryImplementor.class);
        }
        catch (PersistenceException | ClassCastException exc)
        {
            logger.warn("Dachs: the EntityManagerFactory is not backed by Hibernate ({}), Hibernate entity events will not be reported", emf.getClass().getName());
            return false;
        }

        final EventListenerRegistry registry = sessionFactory.getEventListenerRegistry();
        registry.appendListeners(EventType.PRE_INSERT, listener);
        registry.appendListeners(EventType.POST_INSERT, listener);
        registry.appendListeners(EventType.PRE_UPDATE, listener);
        registry.appendListeners(EventType.POST_UPDATE, listener);
        registry.appendListeners(EventType.PRE_DELETE, listener);
        registry.appendListeners(EventType.POST_DELETE, listener);
        return true;
    }

    public boolean isRegistered()
    {
        return registered;
    }
}
