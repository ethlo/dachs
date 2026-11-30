package com.ethlo.dachs.hibernate;

import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.hibernate.event.service.spi.EventListenerRegistry;
import org.hibernate.event.spi.EventType;

import com.ethlo.dachs.InternalEntityListener;
import jakarta.persistence.EntityManagerFactory;

/**
 * Registers a {@link HibernateEntityEventListener} with the event listener registry of a Hibernate session factory.
 */
public final class HibernateEventListenerRegistrar
{
    private HibernateEventListenerRegistrar()
    {
    }

    public static HibernateEntityEventListener register(EntityManagerFactory emf, InternalEntityListener internalEntityListener)
    {
        final HibernateEntityEventListener listener = new HibernateEntityEventListener(internalEntityListener);
        final EventListenerRegistry registry = emf.unwrap(SessionFactoryImplementor.class).getEventListenerRegistry();
        registry.appendListeners(EventType.PRE_INSERT, listener);
        registry.appendListeners(EventType.POST_INSERT, listener);
        registry.appendListeners(EventType.PRE_UPDATE, listener);
        registry.appendListeners(EventType.POST_UPDATE, listener);
        registry.appendListeners(EventType.PRE_DELETE, listener);
        registry.appendListeners(EventType.POST_DELETE, listener);
        return listener;
    }
}
