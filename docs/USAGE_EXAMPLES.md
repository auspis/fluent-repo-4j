# Usage Examples

Concrete examples for common use cases. All examples assume H2 (test) or any standard JDBC database (production).

## Table of Contents

1. [Application-Provided ID](#1-application-provided-id)
2. [Database Auto-Increment (IDENTITY)](#2-database-auto-increment-identity)
3. [FluentPersistable for Explicit State Control](#3-fluentpersistable-for-explicit-state-control)
4. [Persistable with UUID](#4-persistable-with-uuid)
5. [CRUD Operations](#5-crud-operations)
6. [Spring Transactions](#6-spring-transactions)
7. [Convention-Based Column Mapping](#7-convention-based-column-mapping)
8. [OptimisticLockingFailureException on Update](#8-optimisticlockingfailureexception-on-update)
9. [Multi-DataSource Repository Groups](#9-multi-datasource-repository-groups)
10. [Custom Query Fragments](#10-custom-query-fragments)
11. [Integration Test Setup (H2)](#11-integration-test-setup-h2)
12. [Build Hooks](#12-build-hooks)
13. [Split Functional API](#13-split-functional-api)

---

## 1. Application-Provided ID

The simplest strategy: the application sets the ID before calling `save()`.

```java
@Table(name = "users")
public class User {
    @Id
    private Long id;
    private String name;
    private String email;

    private User() {}

    public User(String name, String email) {
        this(null, name, email);
    }

    private User(Long id, String name, String email) {
        this.id = id;
        this.name = name;
        this.email = email;
    }

    public void setName(String name) {
        this.name = name;
    }

    public User withId(long id) {
        return new User(id, this.name, this.email);
    }
}

public interface UserRepository extends CrudRepository<User, Long> {}
```

```java
// INSERT: id non-null, not in DB → INSERT_PROVIDED_ID
User user = new User("Alice", "alice@example.com").withId(1L);
userRepository.save(user);

// UPDATE: id non-null, exists in DB → UPDATE
user.setName("Alice Updated");
userRepository.save(user);
```

**Decision path**: id non-null → `existsById()` → INSERT or UPDATE.

---

## 2. Database Auto-Increment (IDENTITY)

The database generates the ID via `AUTO_INCREMENT` / `IDENTITY` / `SERIAL`.

```java
@Table(name = "cart_items")
public class CartItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cart_id")
    private Long cartId;

    @Column(name = "product_id")
    private Long productId;

    @Column(name = "product_name")
    private String productName;

    @Column(name = "unit_price")
    private Double unitPrice;

    @Column(name = "quantity")
    private Integer quantity;

    private CartItem() {}

    public CartItem(Long cartId, Long productId, String productName, Double unitPrice, Integer quantity) {
        this.cartId = cartId;
        this.productId = productId;
        this.productName = productName;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public Long getId() {
        return id;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }
}

public interface CartItemRepository extends CrudRepository<CartItem, Long> {}
```

```java
// INSERT: id == null → INSERT_AUTO_ID, library reads generated key and sets id on entity
CartItem item = new CartItem(null, null, "Coffee Cup", 9.99, 2);
CartItem saved = cartItemRepository.save(item);
System.out.println(saved.getId()); // e.g. 1 — set by the library

// UPDATE: id non-null, exists in DB → UPDATE
saved.setQuantity(5);
cartItemRepository.save(saved);
```

**Error case**: if you manually set an id on an IDENTITY entity and that id doesn't exist in the DB, `save()` throws `IllegalStateException`.

---

## 3. FluentPersistable for Explicit State Control

Implement `FluentPersistable<ID>` to control the new/existing decision yourself. The `SaveDecisionResolver` honours `isNew()` and **skips the `existsById()` DB call entirely**.

```java
import ch.lazymaple.f4j.repo.FluentPersistable;

@Table(name = "products")
public class Product implements FluentPersistable<Integer> {
    @Id
    private Integer id;
    private String name;
    private Double price;
    private Integer quantity;

    @Transient
    private boolean isNewEntity = true;

    private Product() {}

    public Product(Integer id, String name, Double price, Integer quantity) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.quantity = quantity;
    }

    public void setPrice(Double price) {
        this.price = price;
    }

    @Override
    public Integer getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNewEntity;
    }

    @Override
    public void markPersisted() {
        this.isNewEntity = false;
    }
}

public interface ProductRepository extends CrudRepository<Product, Integer> {}
```

```java
// INSERT: isNew() = true → INSERT_PROVIDED_ID (no existsById call)
Product product = new Product(42, "Widget", 19.99, 100);
productRepository.save(product);

// UPDATE: after save/load, FluentPersistable.markPersisted() is called automatically
product.setPrice(24.99);
productRepository.save(product);  // isNew() = false → UPDATE (no existsById call)
```

> **Important**: `@PostLoad` / `@PostPersist` are JPA callbacks and are **not** triggered in pure JDBC mode.
> When the entity implements `FluentPersistable`, fluent-repo-4j calls `markPersisted()` automatically after saving and after loading from DB.

---

## 4. Persistable with UUID

`FluentPersistable<UUID>` is a natural fit for entities that generate their own UUID at construction time.

```java
import ch.lazymaple.f4j.repo.FluentPersistable;

@Table(name = "orders")
public class Order implements FluentPersistable<UUID> {
    @Id
    private UUID id = UUID.randomUUID();  // always generated at construction

    private String description;

    @Transient
    private boolean isNewEntity = true;

    private Order() {}

    public Order(String description) {
        this.description = description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    @Override
    public UUID getId() { return id; }

    @Override
    public boolean isNew() { return isNewEntity; }

    @Override
    public void markPersisted() { this.isNewEntity = false; }
}
```

```java
Order order = new Order("New order");
orderRepository.save(order);      // isNew() = true → INSERT

order.setDescription("Updated order");
orderRepository.save(order);      // isNew() = false → UPDATE
```

---

## 5. CRUD Operations

```java
// Count
long total = userRepository.count();

// Find all
Iterable<User> all = userRepository.findAll();

// Find by id
Optional<User> found = userRepository.findById(1L);
found.ifPresent(u -> System.out.println(u.getName()));

// Exists
boolean exists = userRepository.existsById(1L);

// Delete by id
userRepository.deleteById(1L);

// Delete entity
User user = userRepository.findById(1L).orElseThrow();
userRepository.delete(user);

// Delete all
userRepository.deleteAll();

// Save multiple
List<User> users = List.of(
    new User("Alice", "a@example.com").withId(10L),
    new User("Bob", "b@example.com").withId(11L)
);
userRepository.saveAll(users);
```

---

## 6. Spring Transactions

```java
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;

    public OrderService(OrderRepository orderRepository, CartItemRepository cartItemRepository) {
        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
    }

    @Transactional
    public void placeOrder(Order order, List<CartItem> items) {
        // Both operations share the same JDBC connection / transaction
        Order saved = orderRepository.save(order);
        items.forEach(cartItemRepository::save);
        // On exception → automatic rollback
    }

    @Transactional(readOnly = true)
    public Optional<Order> findOrder(UUID id) {
        return orderRepository.findById(id);
    }
}
```

---

## 7. Convention-Based Column Mapping

Fields without `@Column` are automatically mapped to `snake_case` column names.

```java
@Table(name = "user_profiles")
public class UserProfile {
    @Id
    private Long id;

    private String firstName;    // → column "first_name"
    private String lastName;     // → column "last_name"
    private Integer postalCode;  // → column "postal_code"

    @Column(name = "email_address")
    private String email;        // → column "email_address" (explicit)

    @Transient
    private String computed;     // → excluded from all SQL
}
```

---

## 8. OptimisticLockingFailureException on Update

When `update()` is called but the row has been deleted between the `existsById()` check and the actual UPDATE, `save()` throws `OptimisticLockingFailureException`.

```java
try {
    userRepository.save(user);
} catch (OptimisticLockingFailureException e) {
    // Entity was deleted by another process between check and update
    // Retry or report error
}
```

This applies to:
- Standard entities: id non-null, existsById returned true, but row gone before UPDATE
- `Persistable` entities: `isNew()` = false, but row doesn't exist

---

## 9. Multi-DataSource Repository Groups

When the application has more than one `DataSource`, configure one `@EnableFluentRepositories` block per repository group.

### Scenario A. Repository Group Bound by `dataSourceRef`

Use this when you want the library to derive `FluentConnectionProvider` and `DSL` from a specific `DataSource`.

```java
@Configuration(proxyBeanMethods = false)
@EnableFluentRepositories(
        basePackages = "com.example.billing",
        dataSourceRef = "billingDataSource",
        transactionManagerRef = "billingTransactionManager")
class BillingRepositoryConfiguration {

    @Bean
    DataSource billingDataSource() {
        return new DriverManagerDataSource("jdbc:h2:mem:billing");
    }

    @Bean
    PlatformTransactionManager billingTransactionManager(DataSource billingDataSource) {
        return new DataSourceTransactionManager(billingDataSource);
    }
}
```

What happens:

- Repositories in `com.example.billing` use `billingDataSource`
- fluent-repo-4j creates a `FluentConnectionProvider` on demand for that repository group
- fluent-repo-4j auto-detects the SQL dialect using the configured `DSLRegistry`

### Scenario B. Repository Group Bound by Explicit `connectionProviderRef` and `dslRef`

Use this when you want complete control over the infrastructure beans.

```java
@Configuration(proxyBeanMethods = false)
@EnableFluentRepositories(
        basePackages = "com.example.reporting",
        connectionProviderRef = "reportingConnectionProvider",
        dslRef = "reportingDsl",
        transactionManagerRef = "reportingTransactionManager")
class ReportingRepositoryConfiguration {

    @Bean
    DataSource reportingDataSource() {
        return new DriverManagerDataSource("jdbc:h2:mem:reporting");
    }

    @Bean
    FluentConnectionProvider reportingConnectionProvider(DataSource reportingDataSource) {
        return new FluentConnectionProvider(reportingDataSource);
    }

    @Bean
    DSL reportingDsl(DataSource reportingDataSource, DSLRegistry registry) {
        return DialectDetector.detect(reportingDataSource, registry);
    }

    @Bean
    PlatformTransactionManager reportingTransactionManager(DataSource reportingDataSource) {
        return new DataSourceTransactionManager(reportingDataSource);
    }
}
```

What happens:

- Repositories in `com.example.reporting` use the exact beans you provide
- No infrastructure is derived automatically for that group
- This is the most explicit and least ambiguous setup

### Scenario C. Multiple `DataSource` Beans with One `@Primary`

Use this when one datasource is the default and only some repository groups need explicit overrides.

```java
@Bean
@Primary
DataSource mainDataSource() {
    return new DriverManagerDataSource("jdbc:h2:mem:main");
}

@Bean
DataSource auditDataSource() {
    return new DriverManagerDataSource("jdbc:h2:mem:audit");
}

@Configuration(proxyBeanMethods = false)
@EnableFluentRepositories(basePackages = "com.example.main")
class MainRepositoryConfiguration {
}
```

What happens:

- Repository groups without explicit refs bind to the primary datasource
- Repository groups with `dataSourceRef` or explicit refs override that default

### Scenario D. Ambiguous Setup Without Refs and Without `@Primary`

This configuration is rejected at startup:

```java
@Bean
DataSource firstDataSource() {
    return new DriverManagerDataSource("jdbc:h2:mem:first");
}

@Bean
DataSource secondDataSource() {
    return new DriverManagerDataSource("jdbc:h2:mem:second");
}

@Configuration(proxyBeanMethods = false)
@EnableFluentRepositories(basePackages = "com.example.repositories")
class RepositoryConfiguration {
}
```

Expected result:

- Startup fails fast
- The error tells you to use `dataSourceRef` or mark one datasource as `@Primary`

### Decision Matrix

|                 Scenario                 |                      What the user configures                       |                            Required beans                             |          Repository binding behavior           |
|------------------------------------------|---------------------------------------------------------------------|-----------------------------------------------------------------------|------------------------------------------------|
| Single datasource                        | Nothing extra                                                       | One `DataSource`                                                      | Uses the single candidate                      |
| Multiple datasources with default        | One `@Primary` datasource                                           | Multiple `DataSource` beans, one `@Primary`                           | Uses the primary datasource when no ref is set |
| Explicit datasource per repository group | `dataSourceRef`, optional `dslRegistryRef`, `transactionManagerRef` | Named `DataSource`, optional named `DSLRegistry`, transaction manager | Derives provider and DSL from that datasource  |
| Full manual infrastructure               | `connectionProviderRef`, `dslRef`, `transactionManagerRef`          | Named `FluentConnectionProvider`, named `DSL`, transaction manager    | Uses the exact infrastructure beans provided   |
| Ambiguous multi-datasource               | Nothing extra                                                       | Two or more `DataSource` beans without `@Primary`                     | Fails fast with configuration error            |

---

## 10. Custom Query Fragments

Use Spring Data's fragment convention to add custom queries via the fluent-sql-4j DSL.

### Fragment with Fluent DSL

```java
// Step 1: Define a fragment interface
public interface UserCustomQueries {
    List<User> findUsersByNameContaining(String namePart);
}

// Step 2: Implement with FluentRepositoryContextAware<User>
public class UserCustomQueriesImpl implements UserCustomQueries, FluentRepositoryContextAware<User> {

    private FluentRepositoryContext<User> context;

    @Override
    public FluentRepositoryContext<User> getFluentRepositoryContext() {
        return context;
    }

    @Override
    public void setFluentRepositoryContext(FluentRepositoryContext<User> context) {
        this.context = context;
    }

    @Override
    public List<User> findUsersByNameContaining(String namePart) {
        DSL dsl = context.dsl();
        Connection conn = context.connectionProvider().getConnection();
        try {
            PreparedStatement ps = dsl.selectAll()
                    .from("users")
                    .where().column("name").like("%" + namePart + "%")
                    .build(conn);
            try (ps; ResultSet rs = ps.executeQuery()) {
                List<User> results = new ArrayList<>();
                while (rs.next()) {
                    // Type-safe mapping — no manual ResultSet extraction needed
                    results.add(context.rowMapper().mapRow(rs, rs.getRow()));
                }
                return results;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Query failed", e);
        } finally {
            context.connectionProvider().releaseConnection(conn);
        }
    }
}

// Step 3: Extend the repository
public interface UserRepository extends CrudRepository<User, Long>, UserCustomQueries {}
```

### Multi-DataSource Fragment Isolation

In a multi-datasource setup, each fragment automatically receives the DSL, connection provider, and entity mapper/writer bound to its repository group:

```java
// Primary database group
@EnableFluentRepositories(
    basePackageClasses = PrimaryUserRepository.class,
    dataSourceRef = "primaryDataSource")
class PrimaryConfig {}

public interface PrimaryCustomQueries { /* queries against primary DB */ }
public abstract class PrimaryCustomQueriesImpl implements PrimaryCustomQueries, FluentRepositoryContextAware<User> {
    // Receives primary DSL, connection provider, row mapper and writer
}
public interface PrimaryUserRepository extends CrudRepository<User, Long>, PrimaryCustomQueries {}

// Secondary database group
@EnableFluentRepositories(
    basePackageClasses = SecondaryUserRepository.class,
    dataSourceRef = "secondaryDataSource")
class SecondaryConfig {}

public interface SecondaryCustomQueries { /* queries against secondary DB */ }
public abstract class SecondaryCustomQueriesImpl implements SecondaryCustomQueries, FluentRepositoryContextAware<User> {
    // Receives secondary DSL, connection provider — complete isolation
}
public interface SecondaryUserRepository extends CrudRepository<User, Long>, SecondaryCustomQueries {}
```

**Note:** Sharing the same fragment bean across repository groups with different datasources is not allowed. The framework detects this at bootstrap time and throws an `IllegalStateException`.

### Non-Aware Fragments

Fragments that don't need DSL access can skip `FluentRepositoryContextAware` entirely:

```java
public interface PlainQueries {
    String greetUser(String name);
}

public class PlainQueriesImpl implements PlainQueries {
    // No FluentRepositoryContextAware — injection is a no-op
    @Override
    public String greetUser(String name) {
        return "Hello, " + name;
    }
}
```

---

## 11. Integration Test Setup (H2)

```java
@Nested
class UserRepositoryIT {

    private Connection connection;
    private FluentRepository<User, Long> repository;

    @BeforeEach
    void setUp() throws SQLException {
        connection = TestDatabaseUtil.H2.createConnection();
        TestDatabaseUtil.H2.createUsersTable(connection);

        DataSource dataSource = new SingleConnectionDataSource(connection, true);
        DSL dsl = DialectDetector.detect(dataSource, DSLRegistry.createWithServiceLoader());
        FluentConnectionProvider connectionProvider = new FluentConnectionProvider(dataSource);
        FluentEntityInformation<User, Long> entityInfo = new FluentEntityInformation<>(User.class);

        repository = new FluentRepository<>(new CoreRepositoryOperations<>(entityInfo, connectionProvider, dsl));
    }

    @AfterEach
    void tearDown() throws SQLException {
        TestDatabaseUtil.H2.closeConnection(connection);
    }

    @Test
    void save_insert() {
        User user = new User("Alice", "alice@example.com").withId(1L);
        repository.save(user);
        assertThat(repository.findById(1L)).isPresent();
    }
}
```

---

## 12. Build Hooks

Build hooks let you observe or react to SQL statement preparation events — before a statement is rendered, after it succeeds, and on rendering failure. Hooks are a feature of fluent-sql-4j and integrate with fluent-repo-4j through the `DSLRegistry`.

A hook receives three events per SQL statement build:

- `onStart(Statement)` — before rendering begins
- `onSuccess(PreparedStatementSpec)` — after rendering completes (SQL + parameters available)
- `onError(Exception)` — if rendering throws

### Built-in: LoggingBuildHook

fluent-sql-4j ships `LoggingBuildHook` which logs SQL build events via SLF4J. It is **disabled by default** and must be explicitly opted in.

#### Option A — JVM system property (zero code change)

Pass the property as a JVM argument before the application starts. The hook is discovered automatically via the ServiceLoader SPI.

```
-Df4j.sql.hooks.build.logging.enabled=true
```

Additional properties (all optional):

|                  Property                   | Default |                     Description                      |
|---------------------------------------------|---------|------------------------------------------------------|
| `f4j.sql.hooks.build.logging.enabled`       | `false` | Enable the logging hook                              |
| `f4j.sql.hooks.build.logging.level`         | `DEBUG` | Log level: `ERROR`, `WARN`, `INFO`, `DEBUG`, `TRACE` |
| `f4j.sql.hooks.build.logging.includeParams` | `false` | Also log the bound parameter values                  |

> **Note:** `application.properties` and `application.yml` values are **not** read from
> `System.getProperties()`. JVM args (`-D`) are the correct way to set these properties when
> using the default auto-configuration.

#### Option B — Spring bean override (idiomatic for Spring Boot, supports `application.yml`)

Override the `DSLRegistry` bean in your application configuration. This is the recommended approach when you want to configure the hook programmatically or drive it from Spring's environment.

```java
import ch.lazymaple.f4j.sql.dsl.DSLRegistry;
import ch.lazymaple.f4j.sql.hook.BuildHookFactory;
import ch.lazymaple.f4j.sql.hook.LoggingBuildHookProvider;
import org.slf4j.LoggerFactory;
import org.slf4j.event.Level;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class FluentSqlHookConfiguration {

    @Bean
    public DSLRegistry fluentDslRegistry() {
        BuildHookFactory loggingFactory = () -> new LoggingBuildHookProvider(
                LoggerFactory.getLogger("f4j.sql.build"),
                Level.DEBUG,
                false,   // includeParams
                true     // enabled
        ).create();
        return DSLRegistry.create(loggingFactory);
    }
}
```

Because `FluentRepositoriesAutoConfiguration` declares its `DSLRegistry` bean with
`@ConditionalOnMissingBean`, your bean takes precedence automatically.

### Custom hook via SPI

For application-wide hooks (e.g., metrics, audit), implement `BuildHook` and `BuildHookProvider`,
then register the provider via the ServiceLoader SPI.

**1. Implement the hook:**

```java
import ch.lazymaple.f4j.sql.ast.Statement;
import ch.lazymaple.f4j.sql.render.PreparedStatementSpec;
import ch.lazymaple.f4j.sql.hook.BuildHook;

public final class AuditBuildHook extends BuildHook {

    @Override
    protected void doBefore(Statement statement) {
        // record query start time, emit start event, etc.
    }

    @Override
    protected void doOnSuccess(PreparedStatementSpec spec) {
        // emit metric, log audit record, etc.
    }

    @Override
    protected void doOnError(Exception error) {
        // emit error metric, alert, etc.
    }
}
```

**2. Implement the provider:**

```java
import ch.lazymaple.f4j.sql.hook.BuildHook;
import ch.lazymaple.f4j.sql.hook.BuildHookProvider;
import java.util.Properties;

public final class AuditBuildHookProvider implements BuildHookProvider {

    private boolean enabled;

    @Override
    public String id() { return "audit"; }

    @Override
    public int order() { return 200; }

    @Override
    public BuildHookProvider configure(Properties properties) {
        this.enabled = Boolean.parseBoolean(
                properties.getProperty("myapp.hooks.audit.enabled", "false"));
        return this;
    }

    @Override
    public boolean isEnabled() { return enabled; }

    @Override
    public BuildHook create() { return new AuditBuildHook(); }
}
```

**3. Register the provider:**

Create `META-INF/services/ch.lazymaple.f4j.sql.hook.BuildHookProvider`:

```
com.example.hooks.AuditBuildHookProvider
```

A provider in a module with its own `module-info.java` is loaded only if your module `requires` it, as the
[migration guide of fluent-sql-4j](https://github.com/auspis/fluent-sql-4j/blob/main/docs/MIGRATION_GUIDE.md#15-module-path)
explains.

With the default auto-configuration (`DSLRegistry.createWithServiceLoader()`), the provider is discovered automatically at startup and configured via `System.getProperties()`.

---

## 13. Split Functional API

Functional repositories are split into read and write contracts, with Spring-style high-level interfaces.

```java
public interface UserRepository
    extends FunctionalCrudRepository<User, Long>,
        FunctionalPagingAndSortingRepository<User, Long> {

    ReadResult<User> findByEmail(String email);
    ReadResult<List<User>> findByName(String name);
    ReadResult<Long> countByActive(Boolean active);
    ReadResult<Boolean> existsByEmail(String email);
}
```

Read single-result example:

```java
ReadResult<User> result = functionalUserRepository.findByEmail("alice@example.com");

result.fold(
        user -> {
            System.out.println("Found user " + user.getId());
            return null;
        },
        () -> {
            System.out.println("User not found");
            return null;
        },
        error -> {
            System.err.println("Read failed: " + error.message());
            return null;
        }
);
```

Read multi-result example (`NotFound` is the empty case):

```java
ReadResult<List<User>> result = functionalUserRepository.findByName("Alice");

result.fold(
        users -> {
            System.out.println("Found " + users.size() + " user(s)");
            return null;
        },
        () -> {
            System.out.println("No users found");
            return null;
        },
        error -> {
            System.err.println("Read failed: " + error.message());
            return null;
        }
);
```

Write example:

```java
WriteResult<Boolean> deleted = functionalUserRepository.deleteById(42L);

deleted.fold(
        ok -> {
            System.out.println("Deleted: " + ok);
            return null;
        },
        error -> {
            System.err.println("Delete failed: " + error.message());
            return null;
        }
);
```

