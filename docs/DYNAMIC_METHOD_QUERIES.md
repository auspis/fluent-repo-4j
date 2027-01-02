# Dynamic Method Queries

This document describes the **dynamic query derivation** feature in fluent-repo-4j:
declaring repository query methods by name (Spring Data–style) and having them
executed via the fluent-sql-4j DSL.

---

## Table of Contents

1. [Architecture Overview](#architecture-overview)
2. [Supported Operators](#supported-operators)
3. [Usage Examples](#usage-examples)
4. [Return Types](#return-types)
5. [Pagination and Sorting](#pagination-and-sorting)
6. [How to Enable](#how-to-enable)
7. [Security: Parameter Binding](#security-parameter-binding)
8. [Caching](#caching)
9. [Limitations](#limitations)

---

## Architecture Overview

```
Repository Method Name
        │
        ▼
  PartTreeAdapter          (Spring Data PartTree → QueryDescriptor)
        │
        ▼
  QueryDescriptor          (neutral intermediate model, cached per Method)
        │
        ▼
  QueryDescriptorToDslMapper  (QueryDescriptor + runtime args → SelectBuilder / DeleteBuilder)
        │
        ▼
  FluentRepositoryQuery    (executes PreparedStatement, maps ResultSet → return type)
```

### Key Components

|            Class             |                                                         Role                                                          |
|------------------------------|-----------------------------------------------------------------------------------------------------------------------|
| `PartTreeAdapter`            | Parses a method name with Spring Data's `PartTree` into a `QueryDescriptor`, with the indexes of the parameters.      |
| `QueryDescriptor`            | Neutral model of a query: operation, distinct flag, max results, predicates, order-by clauses, Pageable/Sort indexes. |
| `PredicateDescriptor`        | The tree of the `WHERE` predicate.                                                                                    |
| `PredicateDescriptorMapper`  | Turns that tree and the runtime arguments into the predicates of fluent-sql-4j.                                       |
| `QueryDescriptorToDslMapper` | Builds the SELECT or the DELETE of a descriptor.                                                                      |
| `FluentRepositoryQuery`      | Implements Spring Data's `RepositoryQuery`: runs the query and maps the result to the return type.                    |
| `FluentQueryLookupStrategy`  | Implements Spring Data's `QueryLookupStrategy`: one `FluentRepositoryQuery` for each method.                          |

---

## Supported Operators

All standard Spring Data method-name keywords are supported:

|           Keyword(s)           |               SQL equivalent                |    Parameters    |
|--------------------------------|---------------------------------------------|------------------|
| `findBy{Prop}`                 | `WHERE col = ?`                             | 1                |
| `findBy{Prop}Not`              | `WHERE col != ?`                            | 1                |
| `findBy{Prop}LessThan`         | `WHERE col < ?`                             | 1                |
| `findBy{Prop}LessThanEqual`    | `WHERE col <= ?`                            | 1                |
| `findBy{Prop}GreaterThan`      | `WHERE col > ?`                             | 1                |
| `findBy{Prop}GreaterThanEqual` | `WHERE col >= ?`                            | 1                |
| `findBy{Prop}Before`           | `WHERE col < ?`                             | 1                |
| `findBy{Prop}After`            | `WHERE col > ?`                             | 1                |
| `findBy{Prop}Between`          | `WHERE col BETWEEN ? AND ?`                 | 2                |
| `findBy{Prop}IsNull`           | `WHERE col IS NULL`                         | 0                |
| `findBy{Prop}IsNotNull`        | `WHERE col IS NOT NULL`                     | 0                |
| `findBy{Prop}Like`             | `WHERE col LIKE ?`                          | 1                |
| `findBy{Prop}NotLike`          | `WHERE col NOT LIKE ?`                      | 1                |
| `findBy{Prop}StartingWith`     | `WHERE col LIKE ?%`                         | 1                |
| `findBy{Prop}EndingWith`       | `WHERE col LIKE %?`                         | 1                |
| `findBy{Prop}Containing`       | `WHERE col LIKE %?%`                        | 1                |
| `findBy{Prop}NotContaining`    | `WHERE NOT (col LIKE %?%)`                  | 1                |
| `findBy{Prop}In`               | `WHERE col IN (?, ?, ...)`                  | 1 (`Collection`) |
| `findBy{Prop}NotIn`            | `WHERE NOT (col IN (?...))`                 | 1 (`Collection`) |
| `findBy{Prop}True`             | `WHERE col = ?` (bound `true`)              | 0                |
| `findBy{Prop}False`            | `WHERE col = ?` (bound `false`)             | 0                |
| `findBy{A}And{B}`              | `WHERE colA = ? AND colB = ?`               | 2                |
| `findBy{A}Or{B}`               | `WHERE colA = ? OR colB = ?`                | 2                |
| `findBy{A}And{B}Or{C}`         | `WHERE (colA = ? AND colB = ?) OR colC = ?` | 3                |

### IgnoreCase variants

Append `IgnoreCase` to any equality or LIKE keyword:

```java
List<User> findByNameIgnoreCase(String name);
// SQL: WHERE LOWER(name) = 'alice'  (value is lowercased at bind time)

List<User> findByNameContainingIgnoreCase(String fragment);
// SQL: WHERE LOWER(name) LIKE '%alice%'
```

### Distinct / Top / First

```java
List<User> findDistinctByEmail(String email);

List<User> findTop3ByAgeGreaterThan(Integer age);

Optional<User> findFirstByName(String name);
```

### Operation prefixes

```java
long countByName(String name);
boolean existsByEmail(String email);
void deleteByName(String name);  // or int, or long
```

---

## Usage Examples

```java
public interface UserRepository extends CrudRepository<User, Long>,
        PagingAndSortingRepository<User, Long> {

    // Single property
    List<User> findByName(String name);

    // Multiple properties with AND
    List<User> findByNameAndEmail(String name, String email);

    // Comparison
    List<User> findByAgeGreaterThan(Integer age);

    // Range
    List<User> findByAgeBetween(Integer min, Integer max);

    // Case-insensitive substring search
    List<User> findByNameContainingIgnoreCase(String fragment);

    // Null check
    List<User> findByEmailIsNull();

    // In-list
    List<User> findByNameIn(Collection<String> names);

    // Boolean flag
    List<User> findByActiveTrue();

    // Count / exists / delete
    long countByActive(Boolean active);
    boolean existsByEmail(String email);
    void deleteByName(String name);

    // Static ORDER BY in method name
    List<User> findByActiveTrueOrderByNameAsc();

    // Runtime Sort parameter
    List<User> findByActive(Boolean active, Sort sort);

    // Paginated
    Page<User> findByActive(Boolean active, Pageable pageable);

    // Limiting
    List<User> findTop5ByAgeGreaterThan(Integer age);
}
```

---

## Return Types

|      Return type      |                                Behaviour                                 |
|-----------------------|--------------------------------------------------------------------------|
| `List<T>`             | Returns all matching entities.                                           |
| `T` (entity)          | Returns the first result, or `null` if none found.                       |
| `Optional<T>`         | Returns `Optional.of(first)` or `Optional.empty()`.                      |
| `Stream<T>`           | Returns a `Stream` over matching entities.                               |
| `Page<T>`             | Requires a `Pageable` parameter; executes a count query + content query. |
| `Slice<T>`            | Requires a `Pageable` parameter; no count query.                         |
| `long` / `Long`       | For `countBy…` or `deleteBy…` with row-count return.                     |
| `boolean` / `Boolean` | For `existsBy…` methods.                                                 |
| `void`                | For `deleteBy…` methods when no return value is needed.                  |

### Functional return types

- Read-derived methods use `ReadResult<T>` wrappers:
  - Single-result find methods: `ReadResult<Entity>` (`NotFound` when no row)
  - Multi-result find methods: `ReadResult<List<Entity>>` (`NotFound` when no rows)
  - Count methods: `ReadResult<Long>`
  - Exists methods: `ReadResult<Boolean>`
- Write-derived delete methods use `WriteResult<T>` wrappers:
  - `WriteResult<Long>`, `WriteResult<Integer>`, or `WriteResult<Boolean>`

---

## Pagination and Sorting

### Runtime `Sort`

```java
List<User> findByActive(Boolean active, Sort sort);

// Usage: repository.findByActive(true, Sort.by(Sort.Direction.DESC, "age"))
```

### Runtime `Pageable`

```java
Page<User> findByActive(Boolean active, Pageable pageable);

// Usage: repository.findByActive(true, PageRequest.of(0, 10, Sort.by("name")))
```

A `Sort` on a property that the entity does not have is rejected with `InvalidDataAccessApiUsageException`.

### Static ORDER BY (from method name)

```java
List<User> findByActiveTrueOrderByNameAsc();
```

---

## How to Enable

Dynamic query methods are enabled automatically when you use `@EnableFluentRepositories`.
No additional configuration is required.

The `FluentRepositoryFactory` registers a `FluentQueryLookupStrategy` which resolves
every method name that follows Spring Data naming conventions. CRUD methods defined
by `CrudRepository` and `PagingAndSortingRepository` continue to be handled by
`FluentRepository` as before.

```java
@SpringBootApplication
@EnableFluentRepositories(basePackages = "com.example.repositories")
public class Application {
    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
```

---

## Security: Parameter Binding

**All parameters are bound via prepared-statement placeholders (`?`)** — never
concatenated into the SQL string. This applies to:

- All comparison values (string, number, boolean, date)
- LIKE pattern wildcards (`%`, `_` are part of the bound value, not the SQL template)
- IN list values
- LOWER() expressions for case-insensitive comparisons

The implementation uses `DslTypeDispatcher.literal(value)`
and the AST predicate constructors (`Comparison`, `Like`, `Between`, `In`) to build
parameterized `PreparedStatement` specs. No string concatenation is used.

---

## Caching

Parsed `QueryDescriptor` objects and `FluentRepositoryQuery` instances are cached
**per `Method`** in `FluentQueryLookupStrategy.cache` (a `ConcurrentHashMap`).

This means:
- Method-name parsing (Spring Data `PartTree`) happens **once** at first invocation.
- Subsequent calls go directly to the cached `FluentRepositoryQuery`, which only
invokes `QueryDescriptorToDslMapper.map(descriptor, args, runtimeParams)` to bind
the runtime arguments and apply any `Sort`/`Pageable` parameters.

---

## Limitations

- **Flat entity properties only.** Dotted paths such as `findByAddress_City(…)` are
  not supported in this release. An `IllegalArgumentException` is thrown if a nested
  path is encountered.
- **No automatic JOINs.** Relational navigation across entity associations is not
  supported. Join support will be added in a future release.
- **No JPA-specific metadata.** The implementation uses only `@Table`, `@Column`,
  and `@Id` annotations (Jakarta Persistence). JPA metamodels, `@Embedded`, and
  `@OneToMany` / `@ManyToOne` are not read.
- **Unsupported operators.** Geographic operators (`NEAR`, `WITHIN`) and `REGEX` are
  not supported and throw `UnsupportedOperationException`.

