package com.ethlo.dachs;

import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Immutable {@link EntityDataChange}. The entity itself is the live entity instance and is not copied.
 */
public final class EntityDataChangeImpl implements EntityDataChange
{
	private final Serializable id;
	private final Object entity;
	private final Map<String, PropertyChange<?>> properties;
	private final Function<String, Object> previousValueReader;

	public EntityDataChangeImpl(Serializable id, Object entity, Collection<PropertyChange<?>> properties)
	{
		this(id, entity, properties, null);
	}

	/**
	 * @param previousValueReader Reads the previous value of a property that has no {@link PropertyChange}, or null to read the field
	 */
	public EntityDataChangeImpl(Serializable id, Object entity, Collection<PropertyChange<?>> properties, Function<String, Object> previousValueReader)
	{
		this.previousValueReader = previousValueReader;
		this.id = id;
		this.entity = entity;
		final Map<String, PropertyChange<?>> props = new TreeMap<>();
		for (PropertyChange<?> propertyChange : properties)
		{
			props.put(propertyChange.getPropertyName(), propertyChange);
		}
		this.properties = Collections.unmodifiableMap(props);
	}

	@Override
	public Serializable getId()
	{
		return id;
	}

	@Override
	public Object getEntity()
	{
		return entity;
	}

	@Override
	public Collection<PropertyChange<?>> getPropertyChanges()
	{
		return Collections.unmodifiableCollection(properties.values());
	}
	
	@Override
	public Object getPreviousValue(String propertyName)
	{
		final Optional<PropertyChange<?>> change = getPropertyChange(propertyName);
		if (change.isPresent())
		{
			return change.get().getOldValue();
		}
		return previousValueReader != null ? previousValueReader.apply(propertyName) : EntityDataChange.super.getPreviousValue(propertyName);
	}

	@Override
	public Optional<PropertyChange<?>> getPropertyChange(String propertyName)
	{
		return Optional.ofNullable(this.properties.get(propertyName));
	}

	@Override
	public int hashCode()
	{
		final int prime = 31;
		int result = 1;
		result = prime * result + ((entity == null) ? 0 : entity.hashCode());
		result = prime * result + ((id == null) ? 0 : id.hashCode());
		result = prime * result + ((properties == null) ? 0 : properties.hashCode());
		return result;
	}

	@Override
	public boolean equals(Object obj)
	{
		if (obj instanceof EntityDataChangeImpl)
		{
			final EntityDataChangeImpl b = (EntityDataChangeImpl) obj;
			return Objects.equals(id, b.id) 
				&& Objects.equals(entity, b.entity)
				&& Objects.equals(properties, b.properties);
		}
		return false;
	}

	@Override
	public String toString()
	{
		return getClass().getSimpleName() + " [id=" + id + ", entity=" + entity + ", properties=" + properties + "]";
	}
}
