# Rules for this project

`fluent-repo-4j` offers Spring Data repositories backed by pure JDBC and the
[fluent-sql-4j](https://github.com/auspis/fluent-sql-4j) DSL. It is a single-module Maven project on Java 21. Always
use the Maven wrapper (`./mvnw`) from the repository root.

## Integration branch of 2.0.0

Until 2.0.0 is ready, `main-v2` takes the place of `main`: each branch starts from it and is merged back into it.
A fix made on `main` is brought into `main-v2` right away. When 2.0.0 is ready, `main` is advanced to `main-v2`
without squashing its commits.

Once `main-v2` is merged into `main`, remove this section, and `main-v2` from the triggers of
`.github/workflows/ci.yml`.

## Scope

- The library integrates through the SPI of Spring Data Commons, and reaches the database with Spring JDBC and
  fluent-sql-4j.
- The mapping is flat: one entity, one table. No relationships, persistence context or other behaviour of an ORM.
- Values reach the database only as parameters of a `PreparedStatement`, and a name that comes from outside, such as
  a sort property, is accepted only if the entity has it.
- The Spring dependencies are `provided`: the application brings their versions.

## Packages

The root package is `ch.lazymaple.f4j.repo`. The packages follow what a user of the library does.

|   Package    |                                      Content                                       |
|--------------|------------------------------------------------------------------------------------|
| the root     | what every application writes: `@EnableFluentRepositories` and `FluentPersistable` |
| `functional` | the functional repositories and their results                                      |
| `fragment`   | what a custom query receives                                                       |
| `query`      | the queries derived from the name of a method                                      |
| `mapping`    | how an entity maps to a table                                                      |
| `repository` | the implementations of the repositories and their factory                          |
| `connection` | the connections, bound to the transactions of Spring                               |
| `boot`       | the auto-configuration of Spring Boot and the detection of the dialect             |

Support shared by the tests of several packages is in the `testsupport` package of the tests.

## Build and test

```bash
./mvnw clean test                       # unit and component tests (fast, no database)
./mvnw clean verify                     # also integration and E2E tests (needs Docker)
./mvnw verify -Dgroups=integration      # only the integration tests
./mvnw verify -Dgroups=e2e              # only the E2E tests
```

Until `fluent-sql-4j` 2.0.0 is on Maven Central, install it first from its `main-v2` branch, in its own clone:

```bash
./mvnw install -DskipTests
```

The CI of GitHub does not have it, so it fails on `main-v2` until then.

## Formatting

Run `./mvnw spotless:apply` before every commit: CI runs `spotless:check` and fails on any difference.
The build installs a git hook (`scripts/pre-commit`) that formats the staged files.

## Java code

- Never use `var`.
- Use reflection only after considering the alternatives, such as to read and write the fields of an entity, and keep
  it in one place, covered by tests.
- Prefer immutable data structures, and a `record` for a simple data carrier.

## Tests

New code is covered by tests, written with JUnit 5, AssertJ and Mockito, with at least 85% of the lines of each
class covered.

|  Category   |                 Marker                 |          Infrastructure           |
|-------------|----------------------------------------|-----------------------------------|
| Unit        | none                                   | none                              |
| Component   | `@ComponentTest` (tag `component`)     | real classes, mocked JDBC         |
| Integration | `@IntegrationTest` (tag `integration`) | H2 in memory                      |
| E2E         | `@E2ETest` (tag `e2e`)                 | real databases via Testcontainers |

The annotations, `TestDatabaseUtil` and `SqlCaptureHelper` come from the test support of fluent-sql-4j: use them
before writing fixtures of your own.

## Notes

What is still to do is in `NOTES.md`.

## Dependencies and plugins

Their updates are found and applied with the `update-maven-dependencies-and-plugins` skill of
`auspis/fluent-devkit-4j`.

## Release

- A release is made with the `publish-new-version` skill of `auspis/fluent-devkit-4j`, which sets the version in the
  POM, writes the release notes, then commits, tags and pushes.
- Pushing a `vX.Y.Z` tag starts `.github/workflows/release.yml`, which checks the tag against the POM version, runs
  the tests and publishes to Maven Central.

