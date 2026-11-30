package com.ethlo.dachs.hibernate.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import com.ethlo.dachs.CollectingEntityChangeListener;
import com.ethlo.dachs.CollectingEntityChangeSetListener;
import com.ethlo.dachs.EntityDataChange;
import com.ethlo.dachs.PropertyChange;
import com.ethlo.dachs.hibernate.HibernateEntityEventListener;
import com.ethlo.dachs.hibernate.HibernateEventListenerRegistrar;
import com.ethlo.dachs.hibernate.test.model.Account;
import com.ethlo.dachs.jpa.NotifyingJpaTransactionManager;
import com.ethlo.dachs.test.AbstractDataRepositoryTest;
import com.ethlo.dachs.test.model.Customer;

/**
 * Behaviour that the shared test-suite does not cover: pre-change callbacks and the auto-configuration wiring.
 */
@SpringBootTest(classes = HibernateCfg.class)
public class HibernateSpecificTest extends AbstractDataRepositoryTest
{
    @Autowired
    private CollectingEntityChangeListener listener;

    @Autowired
    private CollectingEntityChangeSetListener setListener;

    @Autowired
    private ApplicationContext context;

    @BeforeEach
    public void clear()
    {
        listener.clear();
        setListener.clear();
    }

    @Test
    public void autoConfigurationIsApplied()
    {
        assertThat(txnManager).isInstanceOf(NotifyingJpaTransactionManager.class);
        assertThat(context.getBeansOfType(HibernateEntityEventListener.class)).hasSize(1);
        assertThat(context.getBean(HibernateEventListenerRegistrar.class).isRegistered()).isTrue();
    }

    @Test
    public void propertyAccessUpdateIsReported()
    {
        final Long id = txTpl.execute(t ->
        {
            final Account account = new Account("old");
            em.persist(account);
            return account.getId();
        });

        txTpl.executeWithoutResult(t -> em.find(Account.class, id).setName("new"));

        final EntityDataChange updated = getById(setListener.getPostDataChangeSet().getUpdated(), Account.class, id);
        final List<PropertyChange<?>> changes = new ArrayList<>(updated.getPropertyChanges());
        assertThat(changes).hasSize(1);
        assertMatch(changes.get(0), "name", String.class, "old", "new");
    }

    @Test
    public void preCallbacksAreFired()
    {
        final Customer created = customerRepository.save(new Customer("Jack", "Bauer"));
        assertThat(listener.getPreCreated()).hasSize(1);
        assertThat(listener.getPreCreated().get(0).getEntity()).isSameAs(created);

        txTpl.executeWithoutResult(t ->
        {
            final Customer existing = customerRepository.findById(created.getId()).orElseThrow();
            existing.setLastName("Bauer_updated");
        });
        assertThat(listener.getPreUpdated()).hasSize(1);
        final List<PropertyChange<?>> changes = new ArrayList<>(listener.getPreUpdated().get(0).getPropertyChanges());
        assertThat(changes).hasSize(1);
        assertMatch(changes.get(0), "lastName", String.class, "Bauer", "Bauer_updated");

        txTpl.executeWithoutResult(t -> customerRepository.deleteById(created.getId()));
        assertThat(listener.getPreDeleted()).hasSize(1);
    }

    @Test
    public void ignoredFieldsAreNotReported()
    {
        // Customer.version is annotated with @EntityListenerIgnore and changes on every update
        txTpl.executeWithoutResult(t -> customerRepository.findById(1L).orElseThrow().setFirstName("Hughie"));

        final EntityDataChange updated = getById(setListener.getPostDataChangeSet().getUpdated(), Customer.class, 1L);
        assertThat(updated.getPropertyChange("version")).isEmpty();
        assertThat(updated.getPropertyChange("firstName")).isPresent();
    }

    @Test
    public void rollbackDiscardsChanges()
    {
        txTpl.executeWithoutResult(t ->
        {
            customerRepository.save(new Customer("Nina", "Myers"));
            em.flush();
            t.setRollbackOnly();
        });

        assertThat(listener.getRollbackCreated()).hasSize(1);
        assertThat(setListener.getPostDataChangeSet().isEmpty()).isTrue();
    }
}
