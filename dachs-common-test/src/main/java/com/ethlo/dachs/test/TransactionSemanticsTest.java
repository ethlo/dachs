package com.ethlo.dachs.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collection;
import java.util.Currency;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.ethlo.dachs.CollectingEntityChangeListener;
import com.ethlo.dachs.EntityDataChange;
import com.ethlo.dachs.EntityDataChangeSet;
import com.ethlo.dachs.test.model.Customer;
import com.ethlo.dachs.test.model.Product;
import com.ethlo.dachs.test.support.FailingListeners;
import com.ethlo.dachs.test.support.RecordingEntityChangeSetListener;
import com.ethlo.dachs.test.support.TransactionTestConfiguration;
import jakarta.persistence.EntityManagerFactory;

/**
 * Transaction semantics every vendor module must honour: change sets are scoped to the transaction that made the
 * changes, failures after commit never reach the caller, and listeners cannot affect each other.
 * <p>
 * The vendor test configuration must import {@link TransactionTestConfiguration}.
 */
public class TransactionSemanticsTest extends AbstractDataRepositoryTest
{
    @Autowired
    protected RecordingEntityChangeSetListener recording;

    @Autowired
    protected FailingListeners failing;

    @Autowired
    protected TransactionTestConfiguration.CustomerFilteringListener filtering;

    @Autowired
    protected EntityManagerFactory emf;

    @Autowired
    protected CollectingEntityChangeListener entityListener;

    @Autowired
    protected DataSource dataSource;

    private TransactionTemplate requiresNew;

    @BeforeEach
    public void reset()
    {
        recording.clear();
        failing.reset();
        filtering.getDelegate().clear();
        entityListener.clear();
        requiresNew = new TransactionTemplate(txnManager);
        requiresNew.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @AfterEach
    public void stopFailing()
    {
        failing.reset();
    }

    @Test
    public void requiresNewPublishesOnlyItsOwnChangesAndOuterPublishesAtItsOwnCommit()
    {
        txTpl.executeWithoutResult(outer ->
        {
            customerRepository.save(new Customer("Outer", "Commit"));
            em.flush();

            requiresNew.executeWithoutResult(inner -> customerRepository.save(new Customer("Inner", "Commit")));

            assertThat(recording.getPre()).hasSize(1);
            assertThat(createdFirstNames(recording.getPre().get(0))).containsExactly("Inner");
            assertThat(recording.getPost()).hasSize(1);
            assertThat(createdFirstNames(recording.getPost().get(0))).containsExactly("Inner");
        });

        assertThat(recording.getPre()).hasSize(2);
        assertThat(createdFirstNames(recording.getPre().get(1))).containsExactly("Outer");
        assertThat(recording.getPost()).hasSize(2);
        assertThat(createdFirstNames(recording.getPost().get(1))).containsExactly("Outer");
    }

    @Test
    public void outerRollbackAfterRequiresNewCommitPublishesNothingForOuter()
    {
        txTpl.executeWithoutResult(outer ->
        {
            customerRepository.save(new Customer("Outer", "Phantom"));
            em.flush();

            requiresNew.executeWithoutResult(inner -> customerRepository.save(new Customer("Inner", "Kept")));

            outer.setRollbackOnly();
        });

        assertThat(customerRepository.findByLastName("Phantom")).isEmpty();
        assertThat(customerRepository.findByLastName("Kept")).hasSize(1);

        assertThat(recording.getPost()).hasSize(1);
        assertThat(createdFirstNames(recording.getPost().get(0))).containsExactly("Inner");
    }

    @Test
    public void rolledBackChangesAreNotPublishedWithTheNextTransaction()
    {
        txTpl.executeWithoutResult(t ->
        {
            customerRepository.save(new Customer("Rolled", "Back"));
            em.flush();
            t.setRollbackOnly();
        });
        assertThat(recording.getPost()).isEmpty();

        txTpl.executeWithoutResult(t -> customerRepository.save(new Customer("Next", "Transaction")));

        assertThat(recording.getPost()).hasSize(1);
        assertThat(createdFirstNames(recording.getPost().get(0))).containsExactly("Next");
    }

    @Test
    public void changesFromAnotherTransactionManagerDoNotLeakIntoTheNextTransaction()
    {
        final JpaTransactionManager plain = new JpaTransactionManager(emf);
        plain.afterPropertiesSet();

        new TransactionTemplate(plain).executeWithoutResult(t ->
        {
            em.persist(new Customer("Other", "Manager"));
            em.flush();
        });
        assertThat(customerRepository.findByLastName("Manager")).hasSize(1);
        assertThat(recording.getPost()).isEmpty();

        txTpl.executeWithoutResult(t -> customerRepository.save(new Customer("Mine", "Dachs")));

        assertThat(recording.getPre()).hasSize(1);
        assertThat(createdFirstNames(recording.getPre().get(0))).containsExactly("Mine");
        assertThat(recording.getPost()).hasSize(1);
        assertThat(createdFirstNames(recording.getPost().get(0))).containsExactly("Mine");
    }

    @Test
    public void failedCommitReportsAllChangesAsRolledBack()
    {
        // Makes the commit itself fail after preDataChanged: the update of customer 1 is flushed at commit and
        // hits a stale version
        failing.onPreDataChanged(() ->
        {
            em.find(Customer.class, 1L).setFirstName("Stale");
            new JdbcTemplate(dataSource).update("UPDATE customer SET version = version + 1 WHERE id = 1");
        });

        assertThatThrownBy(() -> txTpl.executeWithoutResult(t ->
        {
            customerRepository.save(new Customer("Never", "Committed"));
            em.flush();
        })).isInstanceOf(RuntimeException.class);

        assertThat(customerRepository.findByLastName("Committed")).isEmpty();
        assertThat(recording.getPre()).hasSize(1);
        assertThat(recording.getPost()).isEmpty();
        assertThat(failing.getAfterRollbackCalls()).isEqualTo(1);
        assertThat(entityListener.getRollbackCreated())
                .extracting(c -> ((Customer) c.getEntity()).getFirstName())
                .containsExactly("Never");
    }

    @Test
    public void entityUpdatedInSeveralFlushesIsReportedOnce()
    {
        txTpl.executeWithoutResult(t ->
        {
            final Customer customer = customerRepository.findById(1L).orElseThrow();
            customer.setFirstName("First");
            em.flush();
            customer.setFirstName("Second");
            customer.setLastName("Changed");
            em.flush();
        });

        assertThat(recording.getPost()).hasSize(1);
        final Collection<EntityDataChange> updated = recording.getPost().get(0).getUpdated();
        assertThat(updated).hasSize(1);
        final EntityDataChange change = updated.iterator().next();
        assertThat(change.getId()).isEqualTo(1L);
        assertMatch(change.getPropertyChange("firstName").orElseThrow(), "firstName", String.class, "Hugh", "Second");
        assertMatch(change.getPropertyChange("lastName").orElseThrow(), "lastName", String.class, "Jackman", "Changed");
    }

    @Test
    public void nonPersistentFieldsAreNotReported()
    {
        txTpl.executeWithoutResult(t -> customerRepository.save(new Customer("Not", "Transient")));

        final EntityDataChange created = customerChange(recording.getPost().get(0).getCreated());
        assertThat(created.getPropertyChange("displayName")).isEmpty();
        assertThat(created.getPropertyChange("sessionToken")).isEmpty();
        assertThat(created.getPropertyChange("firstName")).isPresent();
    }

    @Test
    public void failingPostDataChangedListenerDoesNotFailTheCommitOrSkipOtherListeners()
    {
        failing.failPostDataChanged(true);

        final Customer saved = txTpl.execute(t -> customerRepository.save(new Customer("Saved", "Despite")));

        assertThat(customerRepository.findById(saved.getId())).isPresent();
        assertThat(recording.getPost()).hasSize(1);
        assertThat(createdFirstNames(recording.getPost().get(0))).containsExactly("Saved");
    }

    @Test
    public void failingTransactionListenerDoesNotFailTheCommitOrSkipOtherListeners()
    {
        failing.failTransactionListener(true);

        final Customer saved = txTpl.execute(t -> customerRepository.save(new Customer("Saved", "Anyway")));

        assertThat(customerRepository.findById(saved.getId())).isPresent();
        assertThat(recording.getPost()).hasSize(1);
    }

    @Test
    public void failingTransactionListenerDoesNotHideTheRollbackCause()
    {
        failing.failTransactionListener(true);

        assertThatThrownBy(() -> txTpl.executeWithoutResult(t ->
        {
            customerRepository.save(new Customer("Doomed", "Transaction"));
            throw new IllegalArgumentException("original failure");
        }))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("original failure");

        assertThat(customerRepository.findByLastName("Transaction")).isEmpty();
        assertThat(recording.getPost()).isEmpty();
    }

    @Test
    public void filteringListenerDoesNotChangeWhatOtherListenersReceive()
    {
        txTpl.executeWithoutResult(t ->
        {
            customerRepository.save(new Customer("Filter", "Kept"));
            em.persist(new Product("C4", 1_000, Currency.getInstance("USD")));
        });

        // The filtering listener's delegate sees the filtered view
        final EntityDataChangeSet filteredPost = filtering.getDelegate().getPostDataChangeSet();
        assertThat(filteredPost.getCreated()).noneMatch(c -> c.getEntity() instanceof Product);
        assertThat(customerChange(filteredPost.getCreated()).getPropertyChange("lastName")).isEmpty();

        final EntityDataChangeSet filteredPre = filtering.getDelegate().getPreDataChangeSet();
        assertThat(filteredPre.getCreated()).noneMatch(c -> c.getEntity() instanceof Product);
        assertThat(customerChange(filteredPre.getCreated()).getPropertyChange("lastName")).isEmpty();

        // Listeners called after it still see everything
        for (List<EntityDataChangeSet> sets : List.of(recording.getPre(), recording.getPost()))
        {
            assertThat(sets).hasSize(1);
            final Collection<EntityDataChange> created = sets.get(0).getCreated();
            assertThat(created).anyMatch(c -> c.getEntity() instanceof Product);
            assertThat(customerChange(created).getPropertyChange("lastName"))
                    .map(p -> (Object) p.getNewValue())
                    .contains("Kept");
        }
    }

    @Test
    public void listenersReceiveChangeSetsTheyCannotModify()
    {
        txTpl.executeWithoutResult(t -> customerRepository.save(new Customer("Read", "Only")));

        for (List<EntityDataChangeSet> sets : List.of(recording.getPre(), recording.getPost()))
        {
            assertThat(sets).hasSize(1);
            final EntityDataChangeSet cs = sets.get(0);
            final EntityDataChange change = customerChange(cs.getCreated());
            assertThat(change.getId()).isNotNull();
            assertThatThrownBy(() -> cs.getCreated().clear()).isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> cs.getUpdated().add(change)).isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> cs.getDeleted().add(change)).isInstanceOf(UnsupportedOperationException.class);
            assertThatThrownBy(() -> change.getPropertyChanges().clear()).isInstanceOf(UnsupportedOperationException.class);
        }
    }

    private static EntityDataChange customerChange(Collection<EntityDataChange> changes)
    {
        return changes.stream()
                .filter(c -> c.getEntity() instanceof Customer)
                .findFirst()
                .orElseThrow(() -> new AssertionError("No customer change in " + changes));
    }

    private static List<String> createdFirstNames(EntityDataChangeSet changeSet)
    {
        return changeSet.getCreated().stream()
                .map(EntityDataChange::getEntity)
                .filter(Customer.class::isInstance)
                .map(c -> ((Customer) c).getFirstName())
                .toList();
    }
}
