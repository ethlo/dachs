# dachs-hibernate

This is the [Dachs](https://github.com/ethlo/dachs) module for Hibernate ORM (tested with Hibernate 7.2, as managed by Spring Boot 4).

## Setup

### 1. Add dependency
```xml
<dependency>
  <groupId>com.ethlo.dachs</groupId>
  <artifactId>dachs-hibernate</artifactId>
  <version>${dachs.version}</version>
</dependency>
```

### 2. Spring Boot auto-configuration
No configuration is required. Under the same conditions as Spring Boot's own Hibernate JPA auto-configuration, `DachsHibernateAutoConfiguration` registers Dachs as a listener for Hibernate's insert, update and delete events and installs a `NotifyingJpaTransactionManager`.

If your application defines its own transaction manager, Dachs will not add a second one. In that case, make it a `NotifyingJpaTransactionManager`, or the transactional `EntityChangeSetListener` callbacks will not fire.

| Property | Default | Description |
|---|---|---|
| `com.ethlo.dachs.hibernate.enabled` | `true` | Set to `false` to switch Dachs off. |
| `com.ethlo.dachs.hibernate.explicit-flush` | `true` | Flush the entity manager before commit, so every change is reported to `preDataChanged`. |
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

### Notes
* Updates report the properties Hibernate considers dirty. Changes made only to a collection (for example adding an element to a `@OneToMany`) are not reported as an update of the owning entity.

### Tips

#### Auditing and logging of changes
For auditing purposes, one normally is not interested in an entity's related entities. For example when updating an order that has a reference to a product, we do not want to traverse and log the product entity, we just want to know that the order now references it.

To serialize these changes (and avoiding a huge, potentially recursive graph), Dachs supports `IdentityUtil.toIdentityReferences(Collection<EntityDataChange> list)`
