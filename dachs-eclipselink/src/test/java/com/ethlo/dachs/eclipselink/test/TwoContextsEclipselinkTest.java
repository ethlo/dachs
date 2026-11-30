package com.ethlo.dachs.eclipselink.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.ethlo.dachs.CollectingEntityChangeListener;
import com.ethlo.dachs.test.model.Customer;
import com.ethlo.dachs.test.repository.CustomerRepository;

/**
 * Two application contexts in one JVM (as with Spring's test context cache) must each receive their own events.
 */
public class TwoContextsEclipselinkTest
{
    @Test
    public void eachContextReceivesOnlyItsOwnEvents()
    {
        try (ConfigurableApplicationContext first = start("first");
             ConfigurableApplicationContext second = start("second"))
        {
            final CollectingEntityChangeListener firstListener = first.getBean(CollectingEntityChangeListener.class);
            final CollectingEntityChangeListener secondListener = second.getBean(CollectingEntityChangeListener.class);
            firstListener.clear();
            secondListener.clear();

            first.getBean(CustomerRepository.class).save(new Customer("In", "First"));
            assertThat(firstListener.getPostCreated()).hasSize(1);
            assertThat(secondListener.getPostCreated()).isEmpty();

            second.getBean(CustomerRepository.class).save(new Customer("In", "Second"));
            assertThat(firstListener.getPostCreated()).hasSize(1);
            assertThat(secondListener.getPostCreated()).hasSize(1);
        }
    }

    private static ConfigurableApplicationContext start(String name)
    {
        return new SpringApplicationBuilder(EclipselinkCfg.class)
                .properties(
                        "spring.datasource.url=jdbc:h2:mem:" + name + ";DB_CLOSE_DELAY=-1;MODE=LEGACY",
                        "spring.jpa.properties.eclipselink.session-name=" + name)
                .run();
    }
}
