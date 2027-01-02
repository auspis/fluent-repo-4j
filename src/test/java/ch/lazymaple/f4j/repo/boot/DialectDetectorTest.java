package ch.lazymaple.f4j.repo.boot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import ch.lazymaple.f4j.sql.Result;
import ch.lazymaple.f4j.sql.dsl.DSL;
import ch.lazymaple.f4j.sql.dsl.DSLRegistry;
import ch.lazymaple.f4j.sql.mysql.MysqlDialectPlugin;
import ch.lazymaple.f4j.sql.plugin.standard.StandardSQLDialectPlugin;
import ch.lazymaple.f4j.sql.postgresql.PostgreSqlDSL;
import ch.lazymaple.f4j.sql.testsupport.annotation.ComponentTest;

/**
 * Component test for {@link DialectDetector}.
 * Verifies dialect detection and error-handling branches
 * using mocked JDBC metadata and {@link DSLRegistry}.
 */
@ComponentTest
class DialectDetectorTest {

    private DataSource dataSource;
    private Connection connection;
    private DatabaseMetaData metaData;
    private DSLRegistry registry;
    private DSL expectedDsl;

    @BeforeEach
    void setUp() throws SQLException {
        dataSource = mock(DataSource.class);
        connection = mock(Connection.class);
        metaData = mock(DatabaseMetaData.class);
        registry = mock(DSLRegistry.class);
        expectedDsl = mock(DSL.class);

        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metaData);
        when(metaData.getDatabaseProductName()).thenReturn("MySQL");
        when(metaData.getDatabaseProductVersion()).thenReturn("8.0.35");
    }

    @Nested
    class LookupSucceeds {

        @Test
        void returnsDslForDetectedDialect() {
            when(registry.dslFor(MysqlDialectPlugin.DIALECT_NAME, "8.0.35"))
                    .thenReturn(new Result.Success<>(expectedDsl));

            DSL result = DialectDetector.detect(dataSource, registry);

            assertThat(result).isSameAs(expectedDsl);
        }
    }

    @Nested
    class NoPluginAvailable {

        @Test
        void fallsBackToStandardSql() {
            when(registry.dslFor(MysqlDialectPlugin.DIALECT_NAME, "8.0.35"))
                    .thenReturn(new Result.Failure<>("No plugin found"));
            when(registry.dslFor(MysqlDialectPlugin.DIALECT_NAME)).thenReturn(new Result.Failure<>("No plugin found"));
            when(registry.dslFor(StandardSQLDialectPlugin.DIALECT_NAME)).thenReturn(new Result.Success<>(expectedDsl));

            DSL result = DialectDetector.detect(dataSource, registry);

            assertThat(result).isSameAs(expectedDsl);
        }

        @Test
        void throwsWhenBothDialectAndFallbackFail() {
            when(registry.dslFor(MysqlDialectPlugin.DIALECT_NAME, "8.0.35"))
                    .thenReturn(new Result.Failure<>("No plugin found"));
            when(registry.dslFor(MysqlDialectPlugin.DIALECT_NAME)).thenReturn(new Result.Failure<>("No plugin found"));
            when(registry.dslFor(StandardSQLDialectPlugin.DIALECT_NAME))
                    .thenReturn(new Result.Failure<>("No fallback"));

            assertThatThrownBy(() -> DialectDetector.detect(dataSource, registry))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Cannot detect SQL dialect")
                    .hasMessageContaining(MysqlDialectPlugin.DIALECT_NAME);
        }
    }

    @Test
    void detect_shouldKeepTheDialectOfTheProductForAnUnsupportedVersion() throws SQLException {
        when(metaData.getDatabaseProductName()).thenReturn("PostgreSQL");
        when(metaData.getDatabaseProductVersion()).thenReturn("15.4");

        final DSL dsl = DialectDetector.detect(dataSource, DSLRegistry.createWithServiceLoader());

        assertThat(dsl).isInstanceOf(PostgreSqlDSL.class);
    }

    @Nested
    class ConnectionFailure {

        @Test
        void wrapsSqlExceptionInIllegalState() throws SQLException {
            when(dataSource.getConnection()).thenThrow(new SQLException("Connection refused"));

            assertThatThrownBy(() -> DialectDetector.detect(dataSource, registry))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Failed to detect database dialect")
                    .hasCauseInstanceOf(SQLException.class);
        }
    }
}
