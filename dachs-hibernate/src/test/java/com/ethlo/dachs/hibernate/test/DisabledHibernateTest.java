package com.ethlo.dachs.hibernate.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import com.ethlo.dachs.internal.InternalEntityListener;
import com.ethlo.dachs.hibernate.HibernateEntityEventListener;

@SpringBootTest(classes = HibernateCfg.class, properties = "com.ethlo.dachs.hibernate.enabled=false")
public class DisabledHibernateTest
{
    @Autowired
    private ApplicationContext context;

    @Test
    public void autoConfigurationCanBeSwitchedOff()
    {
        assertThat(context.getBeansOfType(InternalEntityListener.class)).isEmpty();
        assertThat(context.getBeansOfType(HibernateEntityEventListener.class)).isEmpty();
    }
}
