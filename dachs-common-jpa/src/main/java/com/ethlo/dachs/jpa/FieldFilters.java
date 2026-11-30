package com.ethlo.dachs.jpa;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.function.Predicate;

import com.ethlo.dachs.EntityListenerIgnore;
import jakarta.persistence.Transient;

/**
 * Field filters shared by the vendor modules.
 */
public final class FieldFilters
{
    private FieldFilters()
    {
    }

    /**
     * Accepts the fields that hold persistent entity state. Rejects static fields, Java {@code transient} fields,
     * fields annotated with JPA {@link Transient}, and fields annotated with {@link EntityListenerIgnore}.
     *
     * @return the filter
     */
    public static Predicate<Field> persistentFields()
    {
        return field -> !Modifier.isStatic(field.getModifiers())
                && !Modifier.isTransient(field.getModifiers())
                && field.getAnnotation(Transient.class) == null
                && field.getAnnotation(EntityListenerIgnore.class) == null;
    }
}
