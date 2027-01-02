package ch.lazymaple.f4j.repo.query;

import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import org.springframework.data.projection.ProjectionFactory;
import org.springframework.data.repository.core.NamedQueries;
import org.springframework.data.repository.core.RepositoryMetadata;
import org.springframework.data.repository.query.QueryLookupStrategy;
import org.springframework.data.repository.query.RepositoryQuery;

import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.mapping.FluentEntityInformation;
import ch.lazymaple.f4j.sql.dsl.DSL;

/**
 * {@link QueryLookupStrategy} that resolves repository method names to
 * {@link FluentRepositoryQuery} instances via
 * {@link ch.lazymaple.f4j.repo.query.PartTreeAdapter}.
 *
 * <p>Parsed {@link ch.lazymaple.f4j.repo.query.QueryDescriptor}s are cached
 * per {@link Method} inside the {@link FluentRepositoryQuery} itself (at
 * construction time).  This strategy caches the resolved {@link RepositoryQuery}
 * objects per method, so parsing only happens once.
 */
public class FluentQueryLookupStrategy implements QueryLookupStrategy {

    private final FluentConnectionProvider connectionProvider;
    private final DSL dsl;
    private final ConcurrentMap<Method, RepositoryQuery> cache = new ConcurrentHashMap<>();

    public FluentQueryLookupStrategy(FluentConnectionProvider connectionProvider, DSL dsl) {
        this.connectionProvider = connectionProvider;
        this.dsl = dsl;
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public RepositoryQuery resolveQuery(
            Method method, RepositoryMetadata metadata, ProjectionFactory factory, NamedQueries namedQueries) {

        return cache.computeIfAbsent(method, m -> {
            FluentEntityInformation entityInformation = new FluentEntityInformation<>(metadata.getDomainType());
            return new FluentRepositoryQuery<>(m, metadata, factory, entityInformation, connectionProvider, dsl);
        });
    }
}
