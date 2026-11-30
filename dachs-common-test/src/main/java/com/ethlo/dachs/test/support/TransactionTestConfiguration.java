package com.ethlo.dachs.test.support;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import com.ethlo.dachs.CollectingEntityChangeSetListener;
import com.ethlo.dachs.DefaultFilteredEntityChangeSetListener;
import com.ethlo.dachs.EntityChangeSetListener;
import com.ethlo.dachs.TransactionListener;
import com.ethlo.dachs.test.model.Product;

/**
 * Extra listeners used by {@link com.ethlo.dachs.test.TransactionSemanticsTest}. Import it into a vendor test
 * configuration to run that suite.
 */
@Configuration(proxyBeanMethods = false)
public class TransactionTestConfiguration
{
    @Bean
    public RecordingEntityChangeSetListener recordingEntityChangeSetListener()
    {
        return new RecordingEntityChangeSetListener();
    }

    @Bean
    public FailingListeners failingListeners()
    {
        return new FailingListeners();
    }

    @Bean
    public EntityChangeSetListener failingChangeSetListener(FailingListeners failingListeners)
    {
        return failingListeners.changeSetListener();
    }

    @Bean
    public TransactionListener failingTransactionListener(FailingListeners failingListeners)
    {
        return failingListeners.transactionListener();
    }

    @Bean
    public CustomerFilteringListener customerFilteringListener()
    {
        return new CustomerFilteringListener(new CollectingEntityChangeSetListener());
    }

    /**
     * Drops every {@link Product} change and every {@code lastName} property. Runs early, so if it changed the shared
     * change set, later listeners would lose those changes too.
     * <p>
     * Only entities from the shared test model pass, because the field filter needs each property to have a field of
     * the same name, which vendor-specific test entities (such as property-access ones) may not have.
     */
    public static class CustomerFilteringListener extends DefaultFilteredEntityChangeSetListener implements Ordered
    {
        private final CollectingEntityChangeSetListener delegate;

        public CustomerFilteringListener(CollectingEntityChangeSetListener delegate)
        {
            super(delegate, e -> e.getClass().getPackage() == Product.class.getPackage() && !(e instanceof Product), f -> !f.getKey().getName().equals("lastName"));
            this.delegate = delegate;
        }

        public CollectingEntityChangeSetListener getDelegate()
        {
            return delegate;
        }

        @Override
        public int getOrder()
        {
            return Ordered.HIGHEST_PRECEDENCE + 1;
        }
    }
}
