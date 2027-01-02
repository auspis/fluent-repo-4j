package ch.lazymaple.f4j.repo.connection;

import java.sql.Connection;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.ConnectionHolder;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.jdbc.datasource.TransactionAwareDataSourceProxy;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Provides JDBC connections integrated with Spring's transaction management.
 * <p>
 * Uses {@link DataSourceUtils} to obtain connections that are bound to the current
 * Spring-managed transaction (if any). If no transaction is active, a new connection
 * is obtained in auto-commit mode.
 * </p>
 */
public class FluentConnectionProvider {

    private final DataSource dataSource;

    public FluentConnectionProvider(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    private static boolean isPartOfTransaction(ConnectionHolder holder) {
        try {
            // A datasource that takes no part in the transaction keeps its connection in auto-commit
            return !holder.getConnection().getAutoCommit();
        } catch (SQLException unreadable) {
            return true;
        }
    }

    private static TransactionSynchronization refuseCommitWhileRollbackOnly(ConnectionHolder holder) {
        return new TransactionSynchronization() {
            @Override
            public void beforeCommit(boolean readOnly) {
                // A rollback to a savepoint clears the mark
                if (holder.isRollbackOnly()) {
                    throw new UnexpectedRollbackException("Transaction rolled back after a failed database operation");
                }
            }
        };
    }

    /**
     * Obtains a connection from the configured {@link DataSource}.
     * If a Spring-managed transaction is active, returns the connection bound to that transaction.
     * Otherwise, returns a new auto-commit connection.
     */
    public Connection getConnection() {
        return DataSourceUtils.getConnection(dataSource);
    }

    /**
     * Releases the connection back to the pool.
     * If the connection is bound to a Spring-managed transaction, it is NOT closed
     * (the transaction manager will close it when the transaction completes).
     */
    public void releaseConnection(Connection connection) {
        DataSourceUtils.releaseConnection(connection, dataSource);
    }

    /**
     * Marks the transaction of this datasource to be rolled back. Outside a transaction it does nothing.
     *
     * <p>A transaction manager that reads the mark of the connection, such as {@code DataSourceTransactionManager},
     * rolls back; with one that does not, such as {@code JpaTransactionManager}, the commit fails with
     * {@code UnexpectedRollbackException}.
     */
    public void setRollbackOnly() {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            return;
        }
        // The transaction managers of Spring bind the connection to the datasource behind this proxy
        DataSource boundDataSource =
                dataSource instanceof TransactionAwareDataSourceProxy proxy ? proxy.getTargetDataSource() : dataSource;
        if (TransactionSynchronizationManager.getResource(boundDataSource) instanceof ConnectionHolder holder
                && isPartOfTransaction(holder)) {
            holder.setRollbackOnly();
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(refuseCommitWhileRollbackOnly(holder));
            }
        }
    }

    public DataSource getDataSource() {
        return dataSource;
    }
}
