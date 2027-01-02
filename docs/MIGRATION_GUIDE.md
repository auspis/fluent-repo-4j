# Migrating from 1.4.5 to 2.0.0

2.0.0 is a new start: the coordinates and the packages change, and the old names are not kept as aliases. It also
moves to `fluent-sql-4j` 2.0.0: follow its
[migration guide](https://github.com/auspis/fluent-sql-4j/blob/main/docs/MIGRATION_GUIDE.md) for the code that uses
its DSL, such as that of your custom fragments.

Some code compiles as before and behaves differently, so check it even if the build passes:

- a derived query method rejects a `Sort` on a property that the entity does not have: see [Sorting](#3-sorting);
- the system properties of `fluent-sql-4j` are now `f4j.sql.*`, and the old ones are ignored without any warning.

## 1. Dependencies

The groupId goes from `io.github.auspis` to `ch.lazymaple.f4j`; the artifactId is still `fluent-repo-4j`.

```xml
<dependency>
  <groupId>ch.lazymaple.f4j</groupId>
  <artifactId>fluent-repo-4j</artifactId>
  <version>2.0.0</version>
</dependency>
```

The plugins of `fluent-sql-4j` that you declare change too:

|                      1.4.4                       |                    2.0.0                    |
|--------------------------------------------------|---------------------------------------------|
| `io.github.auspis.fluentsql4j:plugin-mysql`      | `ch.lazymaple.f4j:fluent-sql-4j-mysql`      |
| `io.github.auspis.fluentsql4j:plugin-postgresql` | `ch.lazymaple.f4j:fluent-sql-4j-postgresql` |

## 2. Packages

The root package goes from `io.github.auspis.fluentrepo4j` to `ch.lazymaple.f4j.repo`, and the classes below it are
reorganized. Class names do not change, except those of
[section 4](#4-functional-repositories). In the table, packages are relative to the root and `*` stands for the package
and its subpackages.

|                  1.4.5                   |      2.0.0       |
|------------------------------------------|------------------|
| `config.EnableFluentRepositories`        | the root package |
| `config.FluentRepositoriesRegistrar`     | the root package |
| `config.FluentRepositoryConfigExtension` | `repository`     |
| `autoconfigure`, `dialect`               | `boot`           |
| `functional.*`                           | `functional`     |
| `repository.context`                     | `fragment`       |
| `parse`, `query.*`                       | `query`          |
| `meta`, `mapping.*`                      | `mapping`        |
| the root, `connection`, `repository`     | unchanged        |

Update also the names you write as text, such as the loggers in your configuration. On the module path the JAR is the
automatic module `ch.lazymaple.f4j.repo`.

## 3. Sorting

A derived query method, such as `findByName(String name, Sort sort)`, used a property that the entity does not have as
the name of a column. It now throws `InvalidDataAccessApiUsageException`, as `findAll(Sort)` already did. Sort by the
name of a field of the entity; a derived query method also accepts its column.

## 4. Functional repositories

`ReadResult` and `WriteResult` are replaced by two types that differ by whether the value can be missing:

|                    1.4.5                     |                           2.0.0                           |
|----------------------------------------------|-----------------------------------------------------------|
| `ReadResult<T>` of `findById`, one result    | `OptionalResult<T>` (`Found`, `NotFound`, `Failure`)      |
| `ReadResult<T>` of the other reads           | `Result<T>` (`Success`, `Failure`)                        |
| `WriteResult<T>`                             | `Result<T>`                                               |
| `Error`, with `message()` and `cause()`      | `Failure`, with `cause()`, always a `DataAccessException` |
| `NotFound` for an empty list or page         | `Success` with the empty list or page                     |
| `orElse`, `orElseGet`                        | `fold`, or `orIfNotFound` followed by `orElseThrow`       |
| `orElseThrow` throws `IllegalStateException` | `orElseThrow` throws the exception of the failure         |
| `isError`                                    | `isFailure`                                               |

```java
long total = functionalUserRepository.count().fold(count -> count, failure -> -1L);
```

The behaviour changes too:

- writes return a `Failure` for a database error instead of throwing it;
- a `Failure` marks the current transaction to be rolled back: see
  [Transactions](FUNCTIONAL_REPOSITORY.md#transactions);
- saving an entity without the ID that the application provides throws `InvalidDataAccessApiUsageException`, not
  `IllegalArgumentException`, also in the standard repositories;
- `map` of an `OptionalResult` gives `NotFound` for a null value, instead of throwing.

## 5. Your own code on the internals

`DslTypeDispatcher.set` takes and returns an `InsertBuilder<?>`, since `InsertBuilder` is now generic.
