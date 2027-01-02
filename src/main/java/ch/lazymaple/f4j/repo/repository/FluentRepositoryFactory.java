package ch.lazymaple.f4j.repo.repository;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.springframework.data.projection.ProjectionFactory;
import org.springframework.data.repository.core.EntityInformation;
import org.springframework.data.repository.core.RepositoryInformation;
import org.springframework.data.repository.core.RepositoryMetadata;
import org.springframework.data.repository.core.support.RepositoryComposition.RepositoryFragments;
import org.springframework.data.repository.core.support.RepositoryFactorySupport;
import org.springframework.data.repository.core.support.RepositoryFragment;
import org.springframework.data.repository.query.QueryLookupStrategy;
import org.springframework.data.repository.query.QueryLookupStrategy.Key;
import org.springframework.data.repository.query.ValueExpressionDelegate;
import org.springframework.lang.Nullable;

import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.fragment.FluentRepositoryContext;
import ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware;
import ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextFactory;
import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalPagingAndSortingRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalReadRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalWriteRepository;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.mapping.FluentEntityInformation;
import ch.lazymaple.f4j.repo.mapping.FluentEntityRowMapper;
import ch.lazymaple.f4j.repo.mapping.FluentEntityWriter;
import ch.lazymaple.f4j.repo.query.FluentQueryLookupStrategy;
import ch.lazymaple.f4j.sql.dsl.DSL;

/**
 * Factory that creates {@link FluentRepository} instances.
 * Extends Spring Data's {@link RepositoryFactorySupport} to integrate with the
 * standard repository proxy infrastructure.
 *
 * <p>Registers {@link FluentQueryLookupStrategy} so that method-name-derived
 * queries (e.g. {@code findByEmailAndName}) are resolved at repository
 * bootstrap time and executed via the fluent-sql-4j DSL.
 */
public class FluentRepositoryFactory extends RepositoryFactorySupport {

    private final FluentConnectionProvider connectionProvider;
    private final DSL dsl;

    public FluentRepositoryFactory(FluentConnectionProvider connectionProvider, DSL dsl) {
        this.connectionProvider = connectionProvider;
        this.dsl = dsl;
    }

    /**
     * Intercepts repository creation to inject the repository-specific
     * {@link FluentRepositoryContext} into any custom fragment implementation that
     * implements {@link FluentRepositoryContextAware}.
     *
     * <p>User-provided custom fragments (the {@code ...Impl} classes auto-discovered by
     * Spring Data) are passed as the {@code fragments} parameter by the bean infrastructure.
     * This override iterates over them <em>before</em> proxying and injects the context
     * carrying the same {@code DSL} and {@code FluentConnectionProvider} that are used by
     * the base {@link FluentRepository} for this repository group, together with the
     * type-safe {@link FluentEntityRowMapper} and {@link FluentEntityWriter} resolved
     * from the repository's domain type.
     *
     * <p>In multi-datasource configurations this guarantees that each fragment receives the
     * correct datasource-specific DSL, rather than a globally shared instance. If a singleton
     * fragment bean is shared across repository groups with different infrastructure, an
     * {@link IllegalStateException} is thrown at bootstrap time.
     */
    @Override
    public <T> T getRepository(Class<T> repositoryInterface, RepositoryFragments fragments) {
        Class<?> domainType = getRepositoryMetadata(repositoryInterface).getDomainType();
        FluentRepositoryContext<?> context = FluentRepositoryContextFactory.create(dsl, connectionProvider, domainType);
        injectFluentContext(fragments, context);
        return super.getRepository(repositoryInterface, fragments);
    }

    @SuppressWarnings("unchecked")
    void injectFluentContext(RepositoryFragments fragments, FluentRepositoryContext<?> context) {
        for (RepositoryFragment<?> fragment : fragments) {
            fragment.getImplementation()
                    .filter(FluentRepositoryContextAware.class::isInstance)
                    .map(FluentRepositoryContextAware.class::cast)
                    .ifPresent(aware -> {
                        FluentRepositoryContext<?> existing = aware.getFluentRepositoryContext();
                        if (existing != null && !existing.hasSameInfrastructure(context)) {
                            throw new IllegalStateException(
                                    "Fragment " + aware.getClass().getName()
                                            + " is shared across repository groups with different datasources."
                                            + " Create a separate implementation per repository group.");
                        }
                        aware.setFluentRepositoryContext(context);
                    });
        }
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    protected Object getTargetRepository(RepositoryInformation information) {
        FluentEntityInformation entityInformation = new FluentEntityInformation<>(information.getDomainType());
        CoreRepositoryOperations core = new CoreRepositoryOperations<>(entityInformation, connectionProvider, dsl);
        if (isFunctionalRepository(information.getRepositoryInterface())) {
            return new FunctionalReadWriteFluentRepository<>(core);
        }
        return new FluentRepository<>(core);
    }

    @Override
    protected Class<?> getRepositoryBaseClass(RepositoryMetadata metadata) {
        if (isFunctionalRepository(metadata.getRepositoryInterface())) {
            return FunctionalReadWriteFluentRepository.class;
        }
        return FluentRepository.class;
    }

    // Deprecated in Spring Data 4, still the one that Spring Boot 3.5 offers
    @SuppressWarnings("deprecation")
    @Override
    public <T, ID> EntityInformation<T, ID> getEntityInformation(Class<T> domainClass) {
        return new FluentEntityInformation<>(domainClass);
    }

    /**
     * Returns a {@link FluentQueryLookupStrategy} that resolves repository method
     * names to {@link ch.lazymaple.f4j.repo.query.FluentRepositoryQuery}
     * instances via Spring Data's {@code PartTree}.
     */
    // Deprecated in Spring Data 4, still the one that Spring Boot 3.5 offers
    @SuppressWarnings("deprecation")
    @Override
    protected Optional<QueryLookupStrategy> getQueryLookupStrategy(
            @Nullable Key key, ValueExpressionDelegate valueExpressionDelegate) {
        return Optional.of(new FluentQueryLookupStrategy(connectionProvider, dsl));
    }

    /** Exposes the underlying {@link ProjectionFactory} for testing. */
    @Override
    public ProjectionFactory getProjectionFactory() {
        return super.getProjectionFactory();
    }

    static boolean isFunctionalRepository(Class<?> repositoryInterface) {
        return FunctionalReadRepository.class.isAssignableFrom(repositoryInterface)
                || FunctionalPagingAndSortingRepository.class.isAssignableFrom(repositoryInterface)
                || FunctionalWriteRepository.class.isAssignableFrom(repositoryInterface)
                || declaresMethodsWithResults(repositoryInterface);
    }

    private static boolean declaresMethodsWithResults(Class<?> repositoryInterface) {
        List<Method> served = Arrays.stream(repositoryInterface.getMethods())
                .filter(method -> !method.isDefault() && !Modifier.isStatic(method.getModifiers()))
                .filter(FluentRepositoryFactory::isServedByFunctionalRepository)
                .toList();
        if (served.stream().noneMatch(FluentRepositoryFactory::returnsResult)) {
            return false;
        }
        if (!served.stream().allMatch(FluentRepositoryFactory::returnsResult)) {
            throw new IllegalStateException("Declare all the repository methods of " + repositoryInterface.getName()
                    + " with Result or OptionalResult, or none of them");
        }
        return true;
    }

    private static boolean isServedByFunctionalRepository(Method method) {
        return Stream.<Class<?>>of(FunctionalCrudRepository.class, FunctionalPagingAndSortingRepository.class)
                .flatMap(repository -> Arrays.stream(repository.getMethods()))
                .anyMatch(served -> served.getName().equals(method.getName())
                        && served.getParameterCount() == method.getParameterCount());
    }

    private static boolean returnsResult(Method method) {
        return method.getReturnType() == Result.class || method.getReturnType() == OptionalResult.class;
    }
}
