# Changelog

All notable changes to Dachs. Versions follow [semantic versioning](https://semver.org/).

## 2.0.0 (unreleased)

A major release: it removes and changes public API. The 1.x line is maintained on the `v1.x` branch. Everything in 1.5.0 below is included.

### Breaking changes
- Change sets passed to `EntityChangeSetListener`s cannot be modified. `getCreated()`, `getUpdated()`, `getDeleted()` and `EntityDataChange.getPropertyChanges()` throw `UnsupportedOperationException` on modification. All listeners receive the same instance. To pass on a reduced change set, build one with the new `EntityDataChangeSet.of(...)`.
- `EntityDataChangeImpl` is final and immutable: `setId(...)` and `prependIdPropertyChange(...)` are removed.
- `MutableEntityDataChangeSet.clone(...)` is removed. Use `EntityDataChangeSet.copyOf(...)` or `toUnmodifiable()`.
- `InternalEntityListener` moved to `com.ethlo.dachs.internal`. It is not public API; only custom transaction manager configurations that inject it need the new import.
- Removed `EntityChangeListenerAdapter`, `EntityChangeSetAdapter`, `EntityChangeSetListenerAdapter` and `TransactionAdapter`. Implement `EntityChangeListener`, `EntityChangeSetListener` or `TransactionListener` directly; all their methods now have empty defaults.
- Removed the unused `CrudOperation.READ` and `CrudOperation.DISABLE`.
- `IdentityUtil.toIndentityReferences(...)` is renamed `toIdentityReferences(...)`.
- Removed the deprecated `EclipseLinkToSpringContextBridge()` constructor and the static `EclipseLinkToSpringContextBridge.setEntityChangeListener(handler)`. Use `DachsSessionCustomizer`, which registers a bridge per session.

### Added
- `EntityDataChangeSet.of(...)`, `copyOf(...)` and `empty()`, and `MutableEntityDataChangeSet.toUnmodifiable()`.
- `TransactionListener` methods have empty default implementations.
- `EntityDataChange.getPreviousValue(...)`, and `getPropertyChange(Attribute)` / `getPreviousValue(Attribute)` typed metamodel lookups, for EclipseLink and Hibernate (#13).

### Migrating from 1.x
| 1.x | 2.0 |
|---|---|
| `new EntityChangeSetAdapter() { ... }` or `new EntityChangeSetListenerAdapter() { ... }` | `new EntityChangeSetListener() { ... }` |
| `new EntityChangeListenerAdapter() { ... }` | `new EntityChangeListener() { ... }` |
| `new TransactionAdapter() { ... }` | `new TransactionListener() { ... }` |
| `changeset.getCreated().removeIf(...)` in a listener | `EntityDataChangeSet.of(filtered created, updated, deleted)`, or `DefaultFilteredEntityChangeSetListener` |
| `MutableEntityDataChangeSet.clone(cs)` | `EntityDataChangeSet.copyOf(cs)` |
| `import com.ethlo.dachs.InternalEntityListener` | `import com.ethlo.dachs.internal.InternalEntityListener` |
| `identityUtil.toIndentityReferences(list)` | `identityUtil.toIdentityReferences(list)` |

## 1.5.0 (unreleased, `v1.x` branch)

Behaviour changes are marked **(behaviour change)**. Read them before upgrading.

### Added
- `dachs-hibernate`: Hibernate ORM 7 support (#18).
- Startup check: if `EntityChangeSetListener` or `TransactionListener` beans exist but no `NotifyingJpaTransactionManager` runs the transactions, the application fails to start. Set `com.ethlo.dachs.transaction-manager-check=warn` or `off` to relax it **(behaviour change)** (#23).
- `FieldFilters.persistentFields()`, the field filter both auto-configurations now use (#22).
- CI on Java 25, Dependabot and CodeQL (#25).

### Fixed
- `dachs-eclipselink` auto-configuration is registered for Spring Boot 3 and 4 (`AutoConfiguration.imports`). In 1.4.0 it never loaded, and every write failed with a `NullPointerException` (#19).
- Change sets are scoped to the transaction that made the changes (#20):
  - With `PROPAGATION_REQUIRES_NEW`, the inner transaction no longer publishes the outer transaction's changes, and the outer transaction publishes its own changes at its own commit (nothing if it rolls back) **(behaviour change)**.
  - Changes made under another transaction manager, or outside a transaction, no longer leak into the next transaction on the same thread. They are not published to `EntityChangeSetListener`s **(behaviour change)**.
- Exceptions from `postDataChanged`, `TransactionListener` and `rolledBack*` callbacks are logged and no longer reach the caller, who would otherwise see a failure for committed data. The remaining listeners are still called **(behaviour change)** (#20).
- Every `postDataChanged` listener gets its own copy of the change set, and `DefaultFilteredEntityChangeSetListener` no longer modifies the change set it receives **(behaviour change)** (#20).
- When the commit itself fails, `rolledBack*` callbacks receive every change of the transaction (#21).
- `DefaultFilteredEntityChangeSetListener` no longer throws for properties without a field of the same name, such as property-access entities. Such properties are kept (#21).
- Null-safety in `IdentityUtil`, `EntityUtil` and the delete handling (#21).
- An entity flushed several times in a transaction is reported as one update, with the old value from before the first change and the new value from the last **(behaviour change)** (#22).
- Java `transient` and JPA `@Transient` fields are no longer included in create and delete events **(behaviour change)** (#22).
- EclipseLink events are kept per persistence unit, so several application contexts or persistence units in one JVM no longer receive each other's events (#23).

### Changed
- `dachs-common` depends on `slf4j-api` only, no longer on `logback-classic` **(behaviour change)** (#25).
- `dachs-eclipselink` no longer depends on `hibernate-validator`, and uses EclipseLink 5.0.2 (#25).
- Built against Spring Boot 4.0.10 (#25).

### Deprecated
- `EclipseLinkToSpringContextBridge()` and the static `EclipseLinkToSpringContextBridge.setEntityChangeListener(handler)`. They apply one handler to every persistence unit in the JVM (#23).

## 1.4.0

Last release before this changelog was started.
