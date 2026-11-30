package com.ethlo.dachs.hibernate.test;

import org.springframework.boot.test.context.SpringBootTest;

import com.ethlo.dachs.test.TransactionSemanticsTest;

@SpringBootTest(classes = HibernateCfg.class)
public class TransactionSemanticsHibernateTest extends TransactionSemanticsTest
{
}
