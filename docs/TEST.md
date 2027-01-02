# Tests

This document is the canonical reference for building the project, running tests, and generating coverage reports.

## Table of Contents

1. [Building the Project](#building-the-project)
2. [Test Pyramid](#test-pyramid)
3. [Running Tests](#running-tests)
4. [Test Annotations and Isolation](#test-annotations-and-isolation)
5. [Writing Tests](#writing-tests)
6. [Test Coverage (JaCoCo)](#test-coverage-jacoco)
7. [Code Formatting](#code-formatting)
8. [Debugging and SQL Logging](#debugging-and-sql-logging)

---

## Building the Project

```bash
./mvnw clean install              # full build with all tests
./mvnw clean install -DskipTests  # build without running tests
./mvnw clean test                 # compile and run unit + component tests (fast)
./mvnw clean verify               # compile and run all tests (requires Docker for E2E)
```

---

## Test Pyramid

Every test class that is not a plain unit test **must** carry the correct annotation. Do not rely solely on naming conventions.

|    Level    |     Annotation     |         Isolation         |         Database         | Speed  |
|-------------|--------------------|---------------------------|--------------------------|--------|
| Unit        | *(none)*           | Complete                  | No                       | Fast   |
| Component   | `@ComponentTest`   | Real classes, mocked JDBC | No (mocked)              | Fast   |
| Integration | `@IntegrationTest` | Real classes, embedded DB | H2                       | Medium |
| E2E         | `@E2ETest`         | Full system               | Testcontainers (real DB) | Slow   |

**Prefer unit tests** (base of the pyramid). Add component tests when verifying multi-class interaction. Use integration tests only when embedded H2 is needed. Reserve E2E tests for smoke validation on real databases.

---

## Running Tests

|               Command                |                    What runs                     | Requires Docker |
|--------------------------------------|--------------------------------------------------|-----------------|
| `./mvnw test`                        | Unit + Component (fast, no database)             | No              |
| `./mvnw verify`                      | All tests (Unit + Component + Integration + E2E) | Yes (for E2E)   |
| `./mvnw test -Dgroups=component`     | Component tests only                             | No              |
| `./mvnw verify -Dgroups=integration` | Integration tests only (H2)                      | No              |
| `./mvnw verify -Dgroups=e2e`         | E2E tests only (Testcontainers)                  | Yes             |

**How it works:** Surefire (invoked by `./mvnw test`) excludes the `integration` and `e2e` tags, so only unit and component tests run in the fast path. Failsafe (invoked during `./mvnw verify`) picks up those same tags and runs integration and E2E tests against real or embedded databases.

---

## Test Annotations and Isolation

The annotations are in `ch.lazymaple.f4j.sql.testsupport.annotation`, from the test JAR of `fluent-sql-4j-core`.

- `@ComponentTest`: real production classes collaborate, JDBC is mocked.
- `@IntegrationTest`: repository behaviour against an H2 database in memory.
- `@E2ETest`: a real database through Testcontainers, which needs Docker. Keep it for smoke tests.

---

## Writing Tests

### Assertions

Use **AssertJ** for all assertions. Do not use JUnit `assertEquals` directly.

```java
assertThat(userRepository.findById(1L)).isPresent();
assertThat(userRepository.findById(1L).orElseThrow().getName()).isEqualTo("Alice");
assertThat(userRepository.count()).isEqualTo(3L);
```

### Test Fixtures and Entities

- Prefer reusing entities from `ch.lazymaple.f4j.repo.testsupport.domain` (`User`, `CartItem`, `Product`) rather than introducing duplicated local test entities.
- Prefer `ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil` for reusable test database setup, cleanup, and baseline fixtures instead of ad-hoc SQL.
- When the required dataset is not fully covered by `TestDatabaseUtil`, extend it minimally with scenario-specific fixture SQL.

See [USAGE_EXAMPLES.md](USAGE_EXAMPLES.md#11-integration-test-setup-h2) for the setup of an H2 integration test.

### Test Naming

Keep test names compact and behaviour-oriented. Prefer the pattern `methodName_scenario` or `methodName_expectedBehavior`.

`save_insertsNewEntity`, `findById_returnsEmptyWhenNotFound`.

### SQL Capture Helpers

Use `SqlCaptureHelper`, from the test JAR of `fluent-sql-4j-core`, to reduce repetitive mocked JDBC setup in component tests.

---

## Test Coverage (JaCoCo)

`./mvnw clean verify` writes the report in `target/site/jacoco/index.html`.

---

## Code Formatting

The **Spotless** Maven plugin formats Java with Palantir Java Format, and Markdown with Flexmark.

```bash
./mvnw spotless:apply   # apply formatting
./mvnw spotless:check   # verify formatting without modifying files
```

The build installs a git hook, `scripts/pre-commit`, that formats the staged files at each commit.

---

## Debugging and SQL Logging

Enable Spring JDBC debug logging to see every SQL statement executed:

```yaml
logging:
  level:
    org.springframework.jdbc: DEBUG
```

This prints the SQL and bind parameters for every `PreparedStatement` executed through the repository layer.
