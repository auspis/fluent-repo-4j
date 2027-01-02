# Architecture & Internal Components

This document provides a comprehensive view of fluent-repo-4j's internal architecture, component responsibilities, and data flow.

## Table of Contents

1. [Overview](#overview)
2. [Component Responsibilities](#component-responsibilities)
   - [EnableFluentRepositories](#1-enablefluentrepositories-annotation)
   - [FluentRepositoriesRegistrar](#2-fluentrepositoriesregistrar-importbeandefinitionregistrar)
   - [FluentRepositoryFactoryBean](#3-fluentrepositoryfactorybean-factorybean)
   - [FluentRepositoryFactory](#4-fluentrepositoryfactory-repositoryfactorysupport)
   - [FluentRepository](#5-fluentrepositoryt-id-crudrepository-implementation)
   - [FluentConnectionProvider](#6-fluentconnectionprovider)
   - [FluentEntityInformation](#7-fluententityinformationt-id-entityinformation-implementation)
   - [SaveDecisionResolver](#8-savedecisionresolvert-id)
   - [SaveAction](#9-saveaction)
   - [FluentEntityRowMapper](#10-fluententityrowmappert)
   - [FluentEntityWriter](#11-fluententitywritert)
   - [NamingUtils](#12-namingutils)
   - [DialectDetector](#13-dialectdetector)
   - [FluentRepositoriesAutoConfiguration](#14-fluentrepositoriesautoconfiguration)
3. [DSL Layer (fluent-sql-4j)](#dsl-layer-fluent-sql-4j)
4. [Data Flow: Save Operation](#data-flow-save-operation)
5. [Data Flow: FindById Operation](#data-flow-findbyid-operation)
6. [Transaction Binding & Connection Lifecycle](#transaction-binding--connection-lifecycle)
7. [Entity Metadata Caching](#entity-metadata-caching)
8. [Exception Handling](#exception-handling)
9. [Limitations & Design Decisions](#limitations--design-decisions)
10. [Extension Points](#extension-points)
11. [Testing & Debugging](#testing--debugging)

---

## Overview

fluent-repo-4j is a Spring Boot integration layer for **pure JDBC-based repositories**. It bridges the gap between Spring Data Commons (the repository abstraction) and raw JDBC, providing:

- Automatic repository bean creation via Spring Data's factory pattern
- Entity metadata extraction from Jakarta Persistence annotations
- Automatic mapping from ResultSet rows to entity instances
- Spring transaction integration via `DataSourceUtils`
- SQL generation using the fluent-sql-4j DSL

Functional repositories are split into dedicated read/write contracts with a Spring-aligned high-level API:

- High-level: `FunctionalCrudRepository` (CRUD) + `FunctionalPagingAndSortingRepository` (paging/sorting)
- Low-level split: `FunctionalReadRepository` + `FunctionalWriteRepository`
- Results of a value that exists: `Result<T>` (`Success`, `Failure`)
- Results of a value that may be missing: `OptionalResult<T>` (`Found`, `NotFound`, `Failure`)
- Database errors: `FailureHandler` turns them into a `Failure` and marks the transaction to be rolled back

**Design principle**: Minimal Spring coupling while leveraging Spring Data's proven extension points.

---

## Component Responsibilities

### 1. EnableFluentRepositories (Annotation)

**Location**: `ch.lazymaple.f4j.repo.EnableFluentRepositories`

**Purpose**: Entry point for repository scanning and auto-configuration.

**How it works**:
- User places `@EnableFluentRepositories` on a `@Configuration` class (or Spring Boot auto-discovers it via autoconfiguration)
- The annotation imports `FluentRepositoriesRegistrar` via `@Import`

```java
@Configuration
@EnableFluentRepositories(basePackages = "com.example.repositories")
public class RepositoryConfig {
}
```

For multi-datasource applications, each repository group can also declare explicit infrastructure refs:

```java
@Configuration
@EnableFluentRepositories(
   basePackages = "com.example.billing",
   dataSourceRef = "billingDataSource",
   transactionManagerRef = "billingTransactionManager")
class BillingRepositoryConfig {
}
```

---

### 2. FluentRepositoriesRegistrar (ImportBeanDefinitionRegistrar)

**Location**: `ch.lazymaple.f4j.repo.FluentRepositoriesRegistrar`

**Purpose**: Implements Spring's `ImportBeanDefinitionRegistrar` to scan the classpath for `CrudRepository` interface definitions and register bean definitions.

**How it works**:
1. Scans basePackages for interfaces extending `CrudRepository`
2. For each interface found, creates a `BeanDefinition` pointing to `FluentRepositoryFactoryBean`
3. Registers the bean definition in the Spring application context

**Key method**:

```java
void registerBeanDefinitions(AnnotationMetadata importingClassMetadata, BeanDefinitionRegistry registry);
```

---

### 3. FluentRepositoryFactoryBean (FactoryBean)

**Location**: `ch.lazymaple.f4j.repo.repository.FluentRepositoryFactoryBean`

**Purpose**: Spring FactoryBean that instantiates `FluentRepositoryFactory` and creates the actual repository implementation.

**How it works**:
1. Resolves infrastructure for the repository group using explicit refs when present
2. Creates a `FluentRepositoryFactory` passing the `FluentConnectionProvider` and DSL (with the connection provider potentially derived from a `DataSource`)
3. `getObject()` delegates to the factory to create the `FluentRepository<T, ID>` instance
4. Spring Data wraps the implementation with a proxy for transaction handling and method interception

**Why FactoryBean?** Allows initialization of complex bean dependencies (connection provider / DataSource resolution, DSL instantiation) before the repository bean is created.

**Resolution precedence**:

1. `connectionProviderRef` wins over `dataSourceRef`
2. `dslRef` wins over dialect auto-detection
3. If no explicit refs are configured, fluent-repo-4j falls back to a single candidate or `@Primary`
4. If multiple candidates remain ambiguous, startup fails with a clear error message

---

### 4. FluentRepositoryFactory (RepositoryFactorySupport)

**Location**: `ch.lazymaple.f4j.repo.repository.FluentRepositoryFactory`

**Purpose**: Creates `FluentRepository<T, ID>` instances for a given entity type. Implements Spring Data's `RepositoryFactorySupport` SPI.

**How it works**:
1. Analyzes the repository interface (e.g., `UserRepository extends CrudRepository<User, Long>`)
2. Extracts entity type and ID type via Spring Data metadata
3. Instantiates `FluentEntityInformation<User, Long>` to get metadata (table name, columns, ID strategy)
4. Returns a new `FluentRepository<User, Long>` prepared for that entity
5. Injects `FluentRepositoryContext<T>` (DSL + connection provider + row mapper + writer) into custom fragment implementations that implement `FluentRepositoryContextAware<T>`, before the repository proxy is returned. Includes singleton overwrite protection for multi-datasource configurations.

**Key methods**:

```java
UserRepository repository = new FluentRepositoryFactory(connectionProvider, dsl).getRepository(UserRepository.class);
```

---

### 5. FluentRepository<T, ID> (CrudRepository Implementation)

**Location**: `ch.lazymaple.f4j.repo.repository.FluentRepository`

**Purpose**: The actual CRUD implementation. Executes SQL operations against the database using fluent-sql-4j DSL and Spring's `DataSourceUtils`.

**Implemented Methods**:
- `save(T)` – INSERT or UPDATE delegating to `SaveDecisionResolver`
- `findById(ID)` – Single entity lookup
- `findAll()` – Retrieve all entities
- `count()` – Row count for the table
- `deleteById(ID)` – DELETE by primary key
- `existsById(ID)` – Check existence
- `delete(T)` – DELETE by entity (uses `getId()`)
- `deleteAll()` – DELETE all rows (loop-based, not batch)

**Save logic**:

```java
SaveDecisionResolver<User, Long> saveDecisionResolver =
        new SaveDecisionResolver<>(new FluentEntityInformation<>(User.class), userRepository::existsById);

switch (saveDecisionResolver.apply(user)) {
    case INSERT_PROVIDED_ID -> System.out.println("insert with the ID of the entity");
    case INSERT_AUTO_ID -> System.out.println("insert, and read the generated ID");
    case UPDATE -> System.out.println("update");
    case ERROR -> throw new IllegalStateException("an IDENTITY entity with an ID that is not in the database");
}
```

The decision is entirely delegated to `SaveDecisionResolver`. `update()` checks the affected row count and throws `OptimisticLockingFailureException` if the row has disappeared between the existsById check and the update.

**Connection handling**:
- Obtains `Connection` via `FluentConnectionProvider.getConnection()`
- If `@Transactional` is active, `DataSourceUtils` binds the connection to the transaction
- Executes SQL using fluent-sql-4j's prepared statement API
- Connection is automatically released by Spring when the transaction ends

---

### 6. FluentConnectionProvider

**Location**: `ch.lazymaple.f4j.repo.connection.FluentConnectionProvider`

**Purpose**: Abstraction for connection management. Wraps Spring's `DataSourceUtils` to provide transaction-aware connection access.

**How it works**:
- Stores the `DataSource`
- `getConnection()` calls `DataSourceUtils.getConnection(dataSource)`
- If a transaction is active, returns the transactional connection
- Otherwise, returns a new auto-commit connection
- `releaseConnection(conn)` calls `DataSourceUtils.releaseConnection(conn, dataSource)`
- If connection is transactional, does nothing (Spring manages it)
- If auto-commit, closes the connection

**Why wrap DataSourceUtils?** Provides a clean, testable interface for `FluentRepository`.

---

### 7. FluentEntityInformation<T, ID> (EntityInformation Implementation)

**Location**: `ch.lazymaple.f4j.repo.mapping.FluentEntityInformation`

**Purpose**: Extracts and caches metadata about an entity class using Jakarta Persistence annotations.

**Extracted Metadata**:
- **Table name**: From `@Table(name = "...")`, or default to snake_case of class name
- **Columns**: From `@Column(name = "...")` annotations, or auto-derived field names
- **ID field**: Identified by `@Id` annotation
- **ID generation strategy**: Determined by `@GeneratedValue(strategy = ...)` annotation
- `@GeneratedValue(IDENTITY)` → `IdGenerationStrategy.IDENTITY`
- No annotation → `IdGenerationStrategy.PROVIDED`
- **Transient fields**: Identified by `@Transient` annotation (excluded from mapping)

**Key methods**:

```java
FluentEntityInformation<User, Long> userInformation = new FluentEntityInformation<>(User.class);

String tableName = userInformation.getTableName(); // "users"
String idColumn = userInformation.getIdColumnName(); // "id"
Map<String, Field> fieldsByColumn = userInformation.getColumnToFieldMap(); // "created_at" -> field createdAt
Long id = userInformation.getId(user);
userInformation.setId(user, 42L);
boolean isNew = userInformation.isNew(user);
```

**isNew() logic** (Spring Data SPI contract, used by callers outside save()): a `Persistable` entity answers for itself,
any other is new while its ID is `null`.

Note: `save()` does not use `isNew()` directly — it delegates to `SaveDecisionResolver`, which applies richer logic (see below).

---

### 8. SaveDecisionResolver<T, ID>

**Location**: `ch.lazymaple.f4j.repo.repository.SaveDecisionResolver`

**Purpose**: Determines the `SaveAction` to perform for a given entity. Implements `Function<T, SaveAction>` — constructed once per repository with fixed dependencies, stateless at application time.

**Constructor dependencies** (fixed at construction time):
- `FluentEntityInformation<T, ID>` — entity metadata
- `Predicate<ID> existsById` — DB check (bound to `FluentRepository.existsById`)

**Decision logic**:

|                       Condition                       |                            Result                            |
|-------------------------------------------------------|--------------------------------------------------------------|
| Entity implements `Persistable` and `isNew()` = true  | `INSERT_PROVIDED_ID` or `INSERT_AUTO_ID` (based on strategy) |
| Entity implements `Persistable` and `isNew()` = false | `UPDATE` (no DB call)                                        |
| ID is null                                            | `INSERT_PROVIDED_ID` or `INSERT_AUTO_ID` (based on strategy) |
| ID non-null and exists in DB                          | `UPDATE`                                                     |
| ID non-null, not in DB, strategy = PROVIDED           | `INSERT_PROVIDED_ID`                                         |
| ID non-null, not in DB, strategy = IDENTITY           | `ERROR` (inconsistent state)                                 |

**Key property**: `Persistable` path never calls `existsById` — the entity declares its own state.

---

### 9. SaveAction

**Location**: `ch.lazymaple.f4j.repo.repository.SaveAction`

**Purpose**: Enum representing the action to perform in `save()`. Combines operation (INSERT vs UPDATE) with ID mechanism, so `save()` can dispatch with a single exhaustive switch.

```java
public enum SaveAction {
    INSERT_PROVIDED_ID,  // INSERT using app-provided ID
    INSERT_AUTO_ID,      // INSERT, let DB generate ID
    UPDATE,              // UPDATE WHERE id = ?
    ERROR                // Inconsistent state, throw
}
```

**Extensibility**: adding a new `IdGenerationStrategy` (e.g., `SEQUENCE`) requires adding one value here and one case in `SaveDecisionResolver.insertActionFor()` — the switch in `save()` will fail to compile until the new case is handled.

---

### 10. FluentEntityRowMapper<T>

**Location**: `ch.lazymaple.f4j.repo.mapping.FluentEntityRowMapper`

**Purpose**: Implements Spring's `RowMapper<T>` to convert `ResultSet` rows into entity instances.

**How it works**:
1. Receives a `ResultSet` from a query result
2. For each column in the ResultSet:
- Gets the column name
- Finds the corresponding field in the entity class
- Reads the value with `getObject` and converts it to the type of the field
3. Creates an entity instance via reflection and populates fields

**Type conversion**: a number is converted to the numeric type of the field, a `java.sql.Timestamp` to
`LocalDateTime`, a `java.sql.Date` to `LocalDate` and a `byte[]` to `String`; any other value is assigned as the
driver returns it.

---

### 11. FluentEntityWriter<T>

**Location**: `ch.lazymaple.f4j.repo.mapping.FluentEntityWriter`

**Purpose**: Reads the values of an entity, by column name, for INSERT and UPDATE. `getAllColumnValues` includes the
ID, `getNonIdColumnValues` does not, and `@Transient` fields are left out. `DslTypeDispatcher` passes each value to
the builder of fluent-sql-4j, which binds it as a parameter.

---

### 12. NamingUtils

**Location**: `ch.lazymaple.f4j.repo.mapping.NamingUtils`

**Purpose**: Implements convention-based naming: convert Java camelCase field names to snake_case column names.

**Examples**:
- `userName` → `user_name`
- `email` → `email`
- `createdAt` → `created_at`

**Used by**: `FluentEntityInformation` for fields without explicit `@Column` annotation.

---

### 13. DialectDetector

**Location**: `ch.lazymaple.f4j.repo.boot.DialectDetector`

**Purpose**: Auto-detects the database dialect from DataSource metadata and resolves the matching `DSL` instance from the `DSLRegistry`.

**How it works**:
1. Gets the product name and version of the database from its `DatabaseMetaData`
2. Calls `registry.dslFor(productName, productVersion)` — the registry resolves a dialect-specific `DSL` instance through its internal `SqlDialectResolver`, which injects the configured `BuildHookFactory` into the DSL at creation time
3. A version that no plugin supports, such as PostgreSQL 15, keeps the dialect of its product; a product with no plugin gets standard SQL

**Note**: `DialectDetector` lives in fluent-repo-4j (not in fluent-sql-4j) because reading `DatabaseMetaData` requires a JDBC connection; `DSLRegistry` itself is a pure-Java registry with no JDBC dependency.

---

### 14. FluentRepositoriesAutoConfiguration

**Location**: `ch.lazymaple.f4j.repo.boot.FluentRepositoriesAutoConfiguration`

**Purpose**: Spring Boot auto-configuration that enables repository scanning and creates the `DSLRegistry`, `DSL`, and `FluentConnectionProvider` beans.

**How it works**:
- Annotated with `@ConditionalOnClass(DataSource.class)` and ordered after `DataSourceAutoConfiguration`
- `DSLRegistry` bean: `@ConditionalOnMissingBean` — uses `DSLRegistry.createWithServiceLoader()` by default, which discovers both dialect plugins and build hook providers via the Java ServiceLoader SPI
- `DSL` bean: `@ConditionalOnMissingBean` + `@ConditionalOnSingleCandidate(DataSource.class)` — resolved via `DialectDetector.detect()`
- `FluentConnectionProvider` bean: `@ConditionalOnMissingBean` + `@ConditionalOnSingleCandidate(DataSource.class)`

**Customisation via bean override**: Because `DSLRegistry` is declared with `@ConditionalOnMissingBean`, users can fully replace it by defining their own `DSLRegistry` bean. This is the recommended way to inject a custom `BuildHookFactory` (see [USAGE_EXAMPLES.md — Build Hooks](USAGE_EXAMPLES.md#12-build-hooks)).

---

## DSL Layer (fluent-sql-4j)

fluent-repo-4j delegates all SQL generation to fluent-sql-4j. Understanding this layer is useful when customising dialect or hook behaviour.

### Layered architecture

```
SqlDialectPluginRegistry    — plugin discovery only (metadata, no DSL instantiation)
        ↓
SqlDialectResolver          — bridges plugin registry with BuildHookFactory;
                              creates DSL instances with the configured hook policy
        ↓
DSLRegistry                 — caches DSL instances per dialect/version;
                              exposes dslFor(dialect) to callers
```

### Build Hook lifecycle

Rendering a statement is wrapped in the lifecycle of a hook:

```
hookFactory.create()        — obtains a BuildHook instance for this statement
hook.onStart(statement)     — before rendering
rendering (AST → SQL)       — dialect-specific visitor transforms the AST
hook.onSuccess(spec)        — spec contains final SQL string + bound parameters
   or
hook.onError(exception)     — rendering failed (hook error does not suppress original exception)
```

Hooks are fail-safe: an exception in hook methods is caught internally and does not propagate to the caller unless `f4j.sql.hooks.build.internal-errors.enabled=true`.

### DSLRegistry construction

|                 Method                  |    Plugin discovery    |                          Hook policy                           |
|-----------------------------------------|------------------------|----------------------------------------------------------------|
| `DSLRegistry.createWithServiceLoader()` | Java ServiceLoader SPI | `ServiceLoaderBuildHookFactory` reads `System.getProperties()` |
| `DSLRegistry.create(BuildHookFactory)`  | Java ServiceLoader SPI | Explicit factory supplied by caller                            |

fluent-repo-4j auto-configuration uses `createWithServiceLoader()` by default.

---

## Data Flow: Save Operation

```
1. Application calls: repository.save(user)
                        ↓
2. Spring Data proxy intercepts the call
                        ↓
3. Proxy delegates to: FluentRepository.save(user)
                        ↓
4. SaveDecisionResolver.apply(user)  →  SaveAction

   Case A: user implements Persistable
     user.isNew() = true  →  INSERT_PROVIDED_ID or INSERT_AUTO_ID (no DB call)
     user.isNew() = false →  UPDATE (no DB call)

   Case B: standard entity (no Persistable)
     user.id == null      →  INSERT_PROVIDED_ID or INSERT_AUTO_ID
     user.id != null:
       existsById(id) = true  →  UPDATE
       existsById(id) = false:
         strategy = PROVIDED  →  INSERT_PROVIDED_ID
         strategy = IDENTITY  →  ERROR
                        ↓
5. switch(SaveAction):
   INSERT_PROVIDED_ID  →  insertWithProvidedId(entity)
   INSERT_AUTO_ID      →  insertWithIdentity(entity)  (reads generated key, sets entity.id)
   UPDATE              →  update(entity)  (throws OptimisticLockingFailureException if row count = 0)
   ERROR               →  throw IllegalStateException
                        ↓
6. Connection management:
   - FluentConnectionProvider.getConnection() gets a connection
   - If @Transactional active: DataSourceUtils returns the transactional connection
   - If no transaction: DataSourceUtils returns a new auto-commit connection
   - After query execution: DataSourceUtils releases the connection
   - If transactional: connection remains open until transaction commits/rolls back
   - If auto-commit: connection is closed immediately
                        ↓
7. Entity is returned to the caller
```

---

## Data Flow: FindById Operation

```
1. Application calls: repository.findById(1L)
                        ↓
2. Spring Data proxy intercepts the call
                        ↓
3. Proxy delegates to: FluentRepository.findById(1L)
                        ↓
4. FluentRepository:
   - Builds SQL: SELECT * FROM users WHERE id = ?
   - Parameters: [1]
                        ↓
5. Connection handling:
   - FluentConnectionProvider.getConnection() → gets connection (transactional or auto-commit)
   - Executes query → gets ResultSet
   - FluentEntityRowMapper maps ResultSet rows to User instances
   - (For findById, returns at most 1 row)
                        ↓
6. FluentEntityRowMapper:
   - Creates new User instance
   - Iterates over ResultSet columns: id, name, email, age
   - Reads each column with getObject and converts it to the type of the field
   - Sets field values via reflection
   - Returns populated User instance
                        ↓
7. Simple returns: Optional<User>
```

---

## Transaction Binding & Connection Lifecycle

**Key principle**: Connections are managed **entirely by Spring's `DataSourceUtils`**. The library does not implement custom ThreadLocal or ScopedValue storage.

### With @Transactional

```
1. Application calls a method marked @Transactional
                        ↓
2. Spring's TransactionInterceptor intercepts the call
                        ↓
3. TransactionAspect:
   - Gets a connection from DataSource
   - Stores it in the transactional context (ThreadLocal or ScopedValue, Spring's choice)
   - Begins transaction (or joins existing)
                        ↓
4. During method execution:
   - repository.save() calls FluentConnectionProvider.getConnection()
   - DataSourceUtils checks: is there an active transaction?
   - YES → returns the same connection from transactional context
   - Methods on this connection see consistent, isolated data
                        ↓
5. After method execution:
   - Spring's TransactionAspect:
   - Commits or rolls back the transaction
   - Releases the connection back to the DataSource
```

### Without @Transactional (Auto-Commit)

```
1. Application calls repository.findById(1L) (no @Transactional)
                        ↓
2. FluentRepository.findById() calls FluentConnectionProvider.getConnection()
                        ↓
3. DataSourceUtils checks: is there an active transaction?
   NO → DataSource.getConnection() returns a new connection (auto-commit mode)
                        ↓
4. Query executes (auto-commits immediately after execution)
                        ↓
5. FluentConnectionProvider.releaseConnection() → connection is closed
```

---

## Entity Metadata Caching

`FluentEntityInformation` caches metadata per entity class to avoid repeated reflection:

- Table name
- Column mapping (field → column)
- ID field reference
- Transient fields
- ID generation strategy

This is computed once during application startup and reused for every operation.

---

## Exception Handling

Every `SQLException` is translated by Spring's `SQLExceptionTranslator` into its `DataAccessException` hierarchy, so
the application handles database errors in the same way whatever the JDBC driver.

---

## Limitations & Design Decisions

1. **No Persistence Context**: Unlike Hibernate, there is no first-level cache. Each query returns fresh object instances. This is intentional: JDBC is stateless by design.

2. **Single-Table Mapping**: Only flat entity-to-table mapping is supported. No relationships, lazy loading, or join strategies. This keeps the library simple and fast.

3. **SQL Generation via Fluent-SQL-4J**: The library does not generate SQL directly. Instead, it delegates to the fluent-sql-4j library, which provides DSL-based SQL construction. This ensures compatibility with multiple databases.

4. **Custom Query Methods via Derivation or Fragments**: Beyond CRUD, the library supports Spring Data–style method-name derivation (`findByEmail()`, `countByActive()`, etc.) and custom fragment implementations via `FluentRepositoryContextAware<T>`. See [DYNAMIC_METHOD_QUERIES.md](DYNAMIC_METHOD_QUERIES.md) and [USAGE_EXAMPLES.md](USAGE_EXAMPLES.md) for details.

5. **ID Generation Limited to PROVIDED and IDENTITY**

- `PROVIDED`: Application sets the ID
- `IDENTITY`: Database auto-increment

`SEQUENCE` support (for databases like PostgreSQL) is planned for future releases.

---

## Extension Points

1. **Custom fragments**: add methods to a repository with an interface and its implementation.
2. **Infrastructure**: give a repository group its own `FluentConnectionProvider`, `DSL` or `DSLRegistry` bean.
3. **Build hooks**: override the `DSLRegistry` bean with `DSLRegistry.create(BuildHookFactory)` to observe the
   statements, for logging, metrics or audit. See [USAGE_EXAMPLES.md — Build Hooks](USAGE_EXAMPLES.md#12-build-hooks).

---

## Testing & Debugging

When testing repositories:

1. **Use H2 in-memory database** for test isolation (see main `README.md` for examples).
2. **Use `@Transactional` on tests** to rollback after each test (Spring's standard practice).
3. **Enable SQL logging** in application properties:

   ```yaml
   logging.level.org.springframework.jdbc: DEBUG
   ```

