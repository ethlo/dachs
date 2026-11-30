package com.ethlo.dachs.eclipselink.test;

import java.util.Map;
import java.util.TreeMap;

import javax.sql.DataSource;

import org.eclipse.persistence.config.PersistenceUnitProperties;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.jpa.autoconfigure.JpaBaseConfiguration;
import org.springframework.boot.jpa.autoconfigure.JpaProperties;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.vendor.AbstractJpaVendorAdapter;
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.jta.JtaTransactionManager;

import com.ethlo.dachs.CollectingEntityChangeListener;
import com.ethlo.dachs.CollectingEntityChangeSetListener;
import com.ethlo.dachs.test.model.Customer;
import com.ethlo.dachs.test.support.TransactionTestConfiguration;
import com.ethlo.dachs.test.repository.CustomerRepository;

@SpringBootApplication
@EnableTransactionManagement
@EnableJpaRepositories(basePackageClasses = CustomerRepository.class)
@EntityScan(basePackageClasses = Customer.class)
@Import(TransactionTestConfiguration.class)
public class EclipselinkCfg extends JpaBaseConfiguration
{
    protected EclipselinkCfg(DataSource dataSource, JpaProperties properties, ObjectProvider<JtaTransactionManager> jtaTransactionManager)
    {
        super(dataSource, properties, jtaTransactionManager);
    }

    @Override
    protected AbstractJpaVendorAdapter createJpaVendorAdapter()
    {
        return new EclipseLinkJpaVendorAdapter();
    }

    @Override
    @NullMarked
    protected Map<String, Object> getVendorProperties(DataSource dataSource)
    {
        final Map<String, Object> retVal = new TreeMap<>();
        retVal.put(PersistenceUnitProperties.WEAVING, "static");
        retVal.put(PersistenceUnitProperties.DDL_GENERATION, "create-tables");
        return retVal;
    }

    @Bean
    public CollectingEntityChangeSetListener collectingSetListener()
    {
        return new CollectingEntityChangeSetListener();
    }

    @Bean
    public CollectingEntityChangeListener collectingListener()
    {
        return new CollectingEntityChangeListener();
    }
}
