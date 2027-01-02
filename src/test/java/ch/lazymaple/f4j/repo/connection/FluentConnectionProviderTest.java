package ch.lazymaple.f4j.repo.connection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import ch.lazymaple.f4j.sql.testsupport.annotation.ComponentTest;

/**
 * Tests for {@link FluentConnectionProvider}.
 * Verifies delegation to {@link DataSourceUtils} with and without active transactions.
 */
@ComponentTest
class FluentConnectionProviderTest {

    private DataSource dataSource;
    private FluentConnectionProvider provider;
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.h2.Driver");
        ds.setUrl("jdbc:h2:mem:fluent_connection_provider_test;DB_CLOSE_DELAY=-1");
        ds.setUsername("sa");
        ds.setPassword("");

        this.dataSource = ds;
        this.provider = new FluentConnectionProvider(dataSource);
        this.transactionTemplate = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
    }

    @Nested
    class BasicBehavior {

        @Test
        void getDataSource() {
            assertThat(provider.getDataSource()).isSameAs(dataSource);
        }

        @Test
        void getConnection() throws SQLException {
            Connection connection = provider.getConnection();
            try {
                assertThat(connection).isNotNull();
                assertThat(connection.isClosed()).isFalse();
                assertThat(connection.getAutoCommit()).isTrue();
            } finally {
                provider.releaseConnection(connection);
            }
        }

        @Test
        void releaseConnection() throws SQLException {
            Connection connection = provider.getConnection();

            provider.releaseConnection(connection);

            assertThat(connection.isClosed()).isTrue();
        }

        @Test
        void releaseConnection_null() {
            assertThatCode(() -> provider.releaseConnection(null)).doesNotThrowAnyException();
        }
    }

    @Nested
    class SetRollbackOnly {

        private JdbcTemplate jdbcTemplate;

        @BeforeEach
        void setUp() {
            jdbcTemplate = new JdbcTemplate(dataSource);
            jdbcTemplate.execute("DROP TABLE IF EXISTS entry");
            jdbcTemplate.execute("CREATE TABLE entry (id INT)");
        }

        @Test
        void setRollbackOnly() {
            final Consumer<TransactionStatus> work = status -> insertAndMark(provider);

            assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(work))
                    .isInstanceOf(UnexpectedRollbackException.class);
            assertThat(entries()).isZero();
        }

        @Test
        void setRollbackOnly_shouldDoNothingOutsideTransaction() {
            insertAndMark(provider);

            assertThat(entries()).isEqualTo(1);
        }

        @Test
        void setRollbackOnly_shouldRollBackBehindTransactionAwareProxy() {
            final DataSource proxy = new TransactionAwareDataSourceProxy(dataSource);
            final TransactionTemplate template = new TransactionTemplate(new DataSourceTransactionManager(proxy));
            final FluentConnectionProvider proxyProvider = new FluentConnectionProvider(proxy);
            final Consumer<TransactionStatus> work = status -> insertAndMark(proxyProvider);

            assertThatThrownBy(() -> template.executeWithoutResult(work))
                    .isInstanceOf(UnexpectedRollbackException.class);
            assertThat(entries()).isZero();
        }

        @Test
        void setRollbackOnly_shouldRollBackWithManagerThatIgnoresTheMark() {
            final TransactionTemplate template =
                    new TransactionTemplate(new MarkIgnoringTransactionManager(dataSource));
            final Consumer<TransactionStatus> work = status -> insertAndMark(provider);

            assertThatThrownBy(() -> template.executeWithoutResult(work))
                    .isInstanceOf(UnexpectedRollbackException.class);
            assertThat(entries()).isZero();
        }

        @Test
        void setRollbackOnly_shouldNotAffectTransactionOfAnotherDataSource() {
            final FluentConnectionProvider otherProvider =
                    new FluentConnectionProvider(new DriverManagerDataSource("jdbc:h2:mem:other_datasource", "sa", ""));

            transactionTemplate.executeWithoutResult(status -> {
                jdbcTemplate.update("INSERT INTO entry VALUES (1)");
                otherProvider.releaseConnection(otherProvider.getConnection());
                otherProvider.setRollbackOnly();
            });

            assertThat(entries()).isEqualTo(1);
        }

        @Test
        void setRollbackOnly_shouldLetOuterTransactionCommitAfterNestedRollback() {
            final TransactionTemplate nested = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
            nested.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);

            transactionTemplate.executeWithoutResult(status -> {
                jdbcTemplate.update("INSERT INTO entry VALUES (1)");
                nested.executeWithoutResult(inner -> {
                    insertAndMark(provider);
                    inner.setRollbackOnly();
                });
            });

            assertThat(entries()).isEqualTo(1);
        }

        private void insertAndMark(FluentConnectionProvider connectionProvider) {
            final Connection connection = connectionProvider.getConnection();
            try (Statement statement = connection.createStatement()) {
                statement.execute("INSERT INTO entry VALUES (2)");
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            } finally {
                connectionProvider.releaseConnection(connection);
            }
            connectionProvider.setRollbackOnly();
        }

        private long entries() {
            return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM entry", Long.class);
        }
    }

    @Nested
    class TransactionalBehavior {

        @Test
        void getConnection() {
            transactionTemplate.executeWithoutResult(status -> {
                Connection providerConnection = provider.getConnection();
                Connection springConnection = DataSourceUtils.getConnection(dataSource);
                Connection secondProviderCall = provider.getConnection();

                assertThat(providerConnection).isSameAs(springConnection);
                assertThat(secondProviderCall).isSameAs(providerConnection);

                provider.releaseConnection(providerConnection);
            });
        }

        @Test
        void releaseConnection() {
            AtomicReference<Connection> txConnectionRef = new AtomicReference<>();

            transactionTemplate.executeWithoutResult(status -> {
                Connection connection = provider.getConnection();
                txConnectionRef.set(connection);

                provider.releaseConnection(connection);

                assertThatCode(() -> assertThat(connection.isClosed()).isFalse())
                        .doesNotThrowAnyException();
            });

            Connection connectionAfterCommit = txConnectionRef.get();
            assertThatCode(() -> assertThat(connectionAfterCommit.isClosed()).isTrue())
                    .doesNotThrowAnyException();
        }
    }

    /** Binds its connection without reading the mark on it, as {@code JpaTransactionManager} does. */
    private static class MarkIgnoringTransactionManager extends AbstractPlatformTransactionManager {

        private static final long serialVersionUID = 1L;

        private final transient DataSource dataSource;

        MarkIgnoringTransactionManager(DataSource dataSource) {
            this.dataSource = dataSource;
        }

        @Override
        protected Object doGetTransaction() {
            return new AtomicReference<Connection>();
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            try {
                final Connection connection = dataSource.getConnection();
                connection.setAutoCommit(false);
                ((AtomicReference<Connection>) transaction).set(connection);
                TransactionSynchronizationManager.bindResource(dataSource, new ConnectionHolder(connection));
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            try {
                connectionOf(status).commit();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            try {
                connectionOf(status).rollback();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }

        @Override
        @SuppressWarnings("unchecked")
        protected void doCleanupAfterCompletion(Object transaction) {
            TransactionSynchronizationManager.unbindResource(dataSource);
            try {
                ((AtomicReference<Connection>) transaction).get().close();
            } catch (SQLException e) {
                throw new IllegalStateException(e);
            }
        }

        @SuppressWarnings("unchecked")
        private static Connection connectionOf(DefaultTransactionStatus status) {
            return ((AtomicReference<Connection>) status.getTransaction()).get();
        }
    }
}
