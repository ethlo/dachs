package com.ethlo.dachs.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collection;
import java.util.Currency;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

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

    private TransactionTemplate requiresNew;

    @BeforeEach
    public void reset()
    {
        recording.clear();
        failing.reset();
        filtering.getDelegate().clear();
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
