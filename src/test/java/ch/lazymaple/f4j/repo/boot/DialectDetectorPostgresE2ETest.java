package ch.lazymaple.f4j.repo.boot;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.mapping.FluentEntityInformation;
import ch.lazymaple.f4j.repo.repository.CoreRepositoryOperations;
import ch.lazymaple.f4j.repo.repository.FluentRepository;
import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.sql.dsl.DSL;
import ch.lazymaple.f4j.sql.dsl.DSLRegistry;
import ch.lazymaple.f4j.sql.postgresql.PostgreSqlDSL;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.E2ETest;

/**
 * E2E smoke test verifying {@link DialectDetector} and basic CRUD
 * against a real PostgreSQL database via Testcontainers.
 */
@E2ETest
@Testcontainers
class DialectDetectorPostgresE2ETest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17");

    private SingleConnectionDataSource dataSource;
    private FluentRepository<User, Long> repository;

    @BeforeEach
    void setUp() throws SQLException {
        dataSource = new SingleConnectionDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword(), true);

        try (Connection connection = dataSource.getConnection()) {
            TestDatabaseUtil.PostgreSQL.dropUsersTable(connection);
            TestDatabaseUtil.PostgreSQL.createUsersTable(connection);
        }

        DSLRegistry registry = DSLRegistry.createWithServiceLoader();
        DSL dsl = DialectDetector.detect(dataSource, registry);
        FluentConnectionProvider connectionProvider = new FluentConnectionProvider(dataSource);
        FluentEntityInformation<User, Long> entityInfo = new FluentEntityInformation<>(User.class);

        repository = new FluentRepository<>(new CoreRepositoryOperations<>(entityInfo, connectionProvider, dsl));
    }

    @AfterEach
    void tearDown() {
        if (dataSource != null) {
            dataSource.destroy();
        }
    }

    @Test
    void detectReturnsDsl() {
        DSLRegistry registry = DSLRegistry.createWithServiceLoader();

        DSL dsl = DialectDetector.detect(dataSource, registry);

        assertThat(dsl).isNotNull().isInstanceOf(PostgreSqlDSL.class);
    }

    @Test
    void saveAndFindById() {
        User user = new User("Alice", "alice@example.com", 30);
        user.setId(1L);

        repository.save(user);

        Optional<User> found = repository.findById(1L);
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Alice");
        assertThat(found.get().getEmail()).isEqualTo("alice@example.com");
    }

    @Test
    void saveUpdate() {
        User user = new User("Bob", "bob@example.com", 25);
        user.setId(2L);
        repository.save(user);

        user.setName("Bob Updated");
        repository.save(user);

        Optional<User> found = repository.findById(2L);
        assertThat(found).isPresent();
        assertThat(found.get().getName()).isEqualTo("Bob Updated");
    }
}
