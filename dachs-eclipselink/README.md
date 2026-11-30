# dachs-eclipselink

This is the [Dachs](https://github.com/ethlo/dachs) module for EclipseLink.

## Setup


### 1. Add dependency
```xml
<dependency>
  <groupId>com.ethlo.dachs</groupId>
  <artifactId>dachs-eclipselink</artifactId>
  <version>${dachs.version}</version>
</dependency>
```

### 2. Enable automatic configuration using Spring Boot
```properties
spring.jpa.properties.eclipselink.session.customizer=com.ethlo.dachs.eclipselink.DachsSessionCustomizer
```

Dachs registers a `NotifyingJpaTransactionManager` named `transactionManager`, unless the application already defines a `NotifyingJpaTransactionManager`. If your configuration extends Spring Boot's `JpaBaseConfiguration`, it already defines a `transactionManager` bean; override that method to return a `NotifyingJpaTransactionManager`:

```java
// com.ethlo.dachs.internal.InternalEntityListener is provided by the Dachs auto-configuration
@Autowired
private ObjectProvider<InternalEntityListener> internalEntityListener;

// Declare the NotifyingJpaTransactionManager return type, so Dachs can see it and does not add its own
@Override
@Bean
public NotifyingJpaTransactionManager transactionManager(ObjectProvider<TransactionManagerCustomizers> customizers)
{
    final NotifyingJpaTransactionManager transactionManager = new NotifyingJpaTransactionManager(internalEntityListener.getObject());
    customizers.ifAvailable(c -> c.customize(transactionManager));
    return transactionManager;
}
```

| Property | Default | Description |
|---|---|---|
| `com.ethlo.dachs.eclipselink.explicit-flush` | `true` | Flush the entity manager before commit, so every change is reported to `preDataChanged`. |
| `com.ethlo.dachs.transaction-manager-check` | `fail` | If `EntityChangeSetListener` or `TransactionListener` beans exist but no `NotifyingJpaTransactionManager` runs the transactions (or the bean named `transactionManager` is another type), startup fails, because those listeners would never be called. Set to `warn` to only log it, or `off`. |

### 3. Register one or more listeners
```java
@Bean
public EntityChangeSetListener entityChangeSetListener()
{
	return new EntityChangeSetListener()
	{
		@Override
		public void postDataChanged(EntityDataChangeSet changes)
		{
			// Will be triggered after commit
		}
	};
}
```

### Tips

#### Auditing and logging of changes
For auditing purposes, one normally is not interested in an entity's related entities. For example when updating an order that has a reference to a product, we do not want to traverse and log the product entity, we just want to know that the order now references it. 

To serialize these changes (and avoiding a huge, potentially recursive graph), Dachs supports `IdentityUtil.toIdentityReferences(Collection<EntityDataChange> list)`
