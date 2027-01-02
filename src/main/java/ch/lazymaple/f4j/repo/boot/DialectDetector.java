package ch.lazymaple.f4j.repo.boot;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

import javax.sql.DataSource;

import ch.lazymaple.f4j.sql.Result;
import ch.lazymaple.f4j.sql.dsl.DSL;
import ch.lazymaple.f4j.sql.dsl.DSLRegistry;
import ch.lazymaple.f4j.sql.plugin.standard.StandardSQLDialectPlugin;

/**
 * The {@link DSL} of the database behind a {@link DataSource}.
 *
 * <pre>{@code DSL dsl = DialectDetector.detect(dataSource, DSLRegistry.createWithServiceLoader());}</pre>
 *
 * <p>A version that no plugin supports, such as PostgreSQL 15, keeps the dialect of its product. A product with no
 * plugin, such as H2, gets the DSL of standard SQL.
 */

// TODO: move to a new module in fluent-sql-4j, e.g. fluent-sql-4j-autodetect
public final class DialectDetector {

    private DialectDetector() {}

    /**
     * The {@link DSL} for the product and version that the database reports, else for the product, else that of
     * standard SQL.
     *
     * @param dataSource the database to inspect
     * @param registry   the dialects to choose from
     * @throws IllegalStateException if the database cannot be read, or not even standard SQL is available
     */
    public static DSL detect(DataSource dataSource, DSLRegistry registry) {
        try (Connection conn = dataSource.getConnection()) {
            DatabaseMetaData meta = conn.getMetaData();
            String productName = meta.getDatabaseProductName();

            Result<DSL> result = registry.dslFor(productName, meta.getDatabaseProductVersion());
            if (result.isSuccess()) {
                return result.orElseThrow();
            }
            Result<DSL> anyVersion = registry.dslFor(productName);
            if (anyVersion.isSuccess()) {
                return anyVersion.orElseThrow();
            }
            Result<DSL> fallback = registry.dslFor(StandardSQLDialectPlugin.DIALECT_NAME);
            if (fallback.isSuccess()) {
                return fallback.orElseThrow();
            }
            throw new IllegalStateException("Cannot detect SQL dialect for database: " + productName
                    + ". Ensure a fluent-sql-4j dialect plugin is on the classpath.");
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to detect database dialect from DataSource", e);
        }
    }
}
