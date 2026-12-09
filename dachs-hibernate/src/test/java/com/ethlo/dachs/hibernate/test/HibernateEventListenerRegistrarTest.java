package com.ethlo.dachs.hibernate.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.hibernate.engine.spi.SessionFactoryImplementor;
import org.junit.jupiter.api.Test;

import com.ethlo.dachs.hibernate.HibernateEntityEventListener;
import com.ethlo.dachs.hibernate.HibernateEventListenerRegistrar;
import com.ethlo.dachs.jpa.DefaultInternalEntityListener;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceException;

public class HibernateEventListenerRegistrarTest
{
    @Test
    public void skipsEntityManagerFactoryNotBackedByHibernate()
    {
        final EntityManagerFactory emf = mock(EntityManagerFactory.class);
        when(emf.unwrap(SessionFactoryImplementor.class)).thenThrow(new PersistenceException("Not Hibernate"));

        final HibernateEntityEventListener listener = new HibernateEntityEventListener(new DefaultInternalEntityListener(emf, null, null, null));
        assertThat(HibernateEventListenerRegistrar.register(emf, listener)).isFalse();
    }
}
