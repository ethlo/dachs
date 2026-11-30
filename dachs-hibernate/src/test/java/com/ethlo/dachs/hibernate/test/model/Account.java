package com.ethlo.dachs.hibernate.test.model;

import jakarta.persistence.Access;
import jakarta.persistence.AccessType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Uses property access where the property name ({@code name}) differs from the backing field ({@code displayName}).
 */
@Entity
@Table(name = "account")
@Access(AccessType.PROPERTY)
public class Account
{
    private Long id;
    private String displayName;

    protected Account()
    {
    }

    public Account(String name)
    {
        this.displayName = name;
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long getId()
    {
        return id;
    }

    public void setId(Long id)
    {
        this.id = id;
    }

    public String getName()
    {
        return displayName;
    }

    public void setName(String name)
    {
        this.displayName = name;
    }
}
