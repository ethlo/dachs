# Changelog

All notable changes to Dachs. Versions follow [semantic versioning](https://semver.org/).

## Unreleased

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
