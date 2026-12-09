package com.ethlo.dachs.hibernate.test;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

import com.ethlo.dachs.CollectingEntityChangeListener;
import com.ethlo.dachs.CollectingEntityChangeSetListener;
import com.ethlo.dachs.hibernate.test.model.Account;
import com.ethlo.dachs.test.model.Customer;
import com.ethlo.dachs.test.support.TransactionTestConfiguration;
import com.ethlo.dachs.test.repository.CustomerRepository;

/**
 * Plain Spring Boot application: Hibernate and Dachs are both wired by auto-configuration.
 * Deliberately in a package that does not component-scan {@code com.ethlo.dachs.hibernate.boot}.
 */
@SpringBootApplication
@EnableJpaRepositories(basePackageClasses = CustomerRepository.class)
@EntityScan(basePackageClasses = {Customer.class, Account.class})
@Import(TransactionTestConfiguration.class)
public class HibernateCfg
{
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
