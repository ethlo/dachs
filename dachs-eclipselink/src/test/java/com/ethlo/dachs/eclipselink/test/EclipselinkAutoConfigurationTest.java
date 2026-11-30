package com.ethlo.dachs.eclipselink.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.transaction.PlatformTransactionManager;

import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.eclipselink.FlushAwareInternalEntityListener;
import com.ethlo.dachs.eclipselink.boot.DachsEclipselinkAutoConfiguration;
import com.ethlo.dachs.jpa.NotifyingJpaTransactionManager;

/**
 * Proves that the Dachs EclipseLink wiring arrives through Spring Boot auto-configuration, not through component scanning.
 * The test configuration lives outside the {@code boot} package, so the only way the beans can appear is through the
 * {@code AutoConfiguration.imports} registration.
 */
@SpringBootTest(classes = EclipselinkCfg.class)
public class EclipselinkAutoConfigurationTest
{
    @Autowired
    private ApplicationContext context;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private InternalEntityListener internalEntityListener;

    @Test
    public void isRegisteredAsAutoConfiguration()
    {
        assertThat(ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates())
                .contains(DachsEclipselinkAutoConfiguration.class.getName());
    }

    @Test
    public void autoConfigurationIsApplied()
    {
        assertThat(context.getBeansOfType(DachsEclipselinkAutoConfiguration.class)).hasSize(1);
        assertThat(transactionManager).isInstanceOf(NotifyingJpaTransactionManager.class);
        assertThat(internalEntityListener).isInstanceOf(FlushAwareInternalEntityListener.class);
    }

    @Test
    public void configurationIsNotComponentScanned()
    {
        assertThat(EclipselinkCfg.class.getPackageName())
                .doesNotStartWith(DachsEclipselinkAutoConfiguration.class.getPackageName());
    }
}
