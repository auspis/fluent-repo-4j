package ch.lazymaple.f4j.repo.fragment;

import java.util.Objects;

import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.sql.dsl.DSL;

/**
 * Immutable carrier for the infrastructure components (DSL and connection provider)
 * resolved at bootstrap time for a repository group.
 *
 * <p>Package-private — only {@link FluentRepositoryContext} exposes these components
 * to custom fragment implementations.
 *
 * @param dsl                the dialect-specific DSL instance for this repository group
 * @param connectionProvider the connection provider bound to this repository group's datasource
 */
record FluentRepositoryInfrastructure(DSL dsl, FluentConnectionProvider connectionProvider) {

    FluentRepositoryInfrastructure {
        Objects.requireNonNull(dsl, "DSL must not be null");
        Objects.requireNonNull(connectionProvider, "FluentConnectionProvider must not be null");
    }
}
