package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.repository.core.support.RepositoryComposition.RepositoryFragments;
import org.springframework.data.repository.core.support.RepositoryFragment;

import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.fragment.FluentRepositoryContext;
import ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware;
import ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextFactory;
import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalPagingAndSortingRepository;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.sql.dsl.DSL;

/**
 * Unit test verifying that {@link FluentRepositoryFactory} injects
 * {@link FluentRepositoryContext} into {@link FluentRepositoryContextAware}
 * fragment implementations when building the repository proxy, including
 * the singleton overwrite guard.
 */
class FluentRepositoryFactoryFragmentTest {

    private final DSL dsl = Mockito.mock(DSL.class);
    private final FluentConnectionProvider connectionProvider = Mockito.mock(FluentConnectionProvider.class);
    private final FluentRepositoryFactory factory = new FluentRepositoryFactory(connectionProvider, dsl);

    @Test
    void awareFragment() {
        AwareFragment aware = new AwareFragment();
        RepositoryFragments fragments = RepositoryFragments.of(RepositoryFragment.implemented(aware));
        FluentRepositoryContext<User> context =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);

        factory.injectFluentContext(fragments, context);

        assertThat(aware.context).isSameAs(context);
        assertThat(aware.context.dsl()).isSameAs(dsl);
        assertThat(aware.context.connectionProvider()).isSameAs(connectionProvider);
        assertThat(aware.context.rowMapper()).isNotNull();
        assertThat(aware.context.writer()).isNotNull();
    }

    @Test
    void nonAwareFragment() {
        NonAwareFragment nonAware = Mockito.mock(NonAwareFragment.class);
        RepositoryFragments fragments = RepositoryFragments.of(RepositoryFragment.implemented(nonAware));
        FluentRepositoryContext<User> context =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);

        factory.injectFluentContext(fragments, context);

        Mockito.verifyNoInteractions(nonAware);
    }

    @Test
    void mixedFragments() {
        AwareFragment aware = new AwareFragment();
        NonAwareFragment nonAware = Mockito.mock(NonAwareFragment.class);
        RepositoryFragments fragments =
                RepositoryFragments.of(RepositoryFragment.implemented(aware), RepositoryFragment.implemented(nonAware));
        FluentRepositoryContext<User> context =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);

        factory.injectFluentContext(fragments, context);

        assertThat(aware.context).isSameAs(context);
        Mockito.verifyNoInteractions(nonAware);
    }

    @Test
    void emptyFragments() {
        RepositoryFragments fragments = RepositoryFragments.empty();
        FluentRepositoryContext<User> context =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);

        assertDoesNotThrow(() -> factory.injectFluentContext(fragments, context));
    }

    @Test
    void idempotentInjection() {
        AwareFragment aware = new AwareFragment();
        RepositoryFragments fragments = RepositoryFragments.of(RepositoryFragment.implemented(aware));
        FluentRepositoryContext<User> context =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);

        factory.injectFluentContext(fragments, context);
        assertDoesNotThrow(() -> factory.injectFluentContext(fragments, context));

        assertThat(aware.context).isSameAs(context);
    }

    @Test
    void singletonOverwriteDifferentDsl() {
        AwareFragment aware = new AwareFragment();
        RepositoryFragments fragments = RepositoryFragments.of(RepositoryFragment.implemented(aware));

        FluentRepositoryContext<User> context1 =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);
        factory.injectFluentContext(fragments, context1);

        DSL otherDsl = Mockito.mock(DSL.class);
        FluentRepositoryContext<User> context2 =
                FluentRepositoryContextFactory.create(otherDsl, connectionProvider, User.class);

        assertThatThrownBy(() -> factory.injectFluentContext(fragments, context2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("shared across repository groups with different datasources");
    }

    @Test
    void singletonOverwriteDifferentConnectionProvider() {
        AwareFragment aware = new AwareFragment();
        RepositoryFragments fragments = RepositoryFragments.of(RepositoryFragment.implemented(aware));

        FluentRepositoryContext<User> context1 =
                FluentRepositoryContextFactory.create(dsl, connectionProvider, User.class);
        factory.injectFluentContext(fragments, context1);

        FluentConnectionProvider otherProvider = Mockito.mock(FluentConnectionProvider.class);
        FluentRepositoryContext<User> context2 = FluentRepositoryContextFactory.create(dsl, otherProvider, User.class);

        assertThatThrownBy(() -> factory.injectFluentContext(fragments, context2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("shared across repository groups with different datasources");
    }

    @Test
    void detectsCrudOnlyFunctionalRepository() {
        assertThat(FluentRepositoryFactory.isFunctionalRepository(CrudOnlyRepository.class))
                .isTrue();
    }

    @Test
    void detectsPagingOnlyFunctionalRepository() {
        assertThat(FluentRepositoryFactory.isFunctionalRepository(PagingOnlyRepository.class))
                .isTrue();
    }

    @Test
    void detectsCombinedFunctionalRepository() {
        assertThat(FluentRepositoryFactory.isFunctionalRepository(CombinedRepository.class))
                .isTrue();
    }

    @Test
    void doesNotDetectNonFunctionalRepository() {
        assertThat(FluentRepositoryFactory.isFunctionalRepository(NonFunctionalRepository.class))
                .isFalse();
    }

    @Test
    void detectsRepositoryThatDeclaresMethodsWithResults() {
        assertThat(FluentRepositoryFactory.isFunctionalRepository(DeclaredResultRepository.class))
                .isTrue();
    }

    @Test
    void rejectsRepositoryThatDeclaresOnlySomeMethodsWithResults() {
        assertThatThrownBy(() -> FluentRepositoryFactory.isFunctionalRepository(MixedDeclarationRepository.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("or none of them");
    }

    // -- Test helpers --

    static class AwareFragment implements FluentRepositoryContextAware<User> {
        FluentRepositoryContext<User> context;

        @Override
        public FluentRepositoryContext<User> getFluentRepositoryContext() {
            return context;
        }

        @Override
        public void setFluentRepositoryContext(FluentRepositoryContext<User> context) {
            this.context = context;
        }

        @SuppressWarnings("unused")
        public void customMethod() {
            // Just a dummy method to verify that the fragment is properly proxied and can have its own methods besides
            // the context accessors.
        }
    }

    interface NonAwareFragment {
        void plainMethod();
    }

    interface CrudOnlyRepository extends FunctionalCrudRepository<User, Long> {}

    interface PagingOnlyRepository extends FunctionalPagingAndSortingRepository<User, Long> {}

    interface CombinedRepository
            extends FunctionalCrudRepository<User, Long>, FunctionalPagingAndSortingRepository<User, Long> {}

    interface NonFunctionalRepository extends org.springframework.data.repository.Repository<User, Long> {}

    interface DeclaredResultRepository extends org.springframework.data.repository.Repository<User, Long> {
        OptionalResult<User> findById(Long id);
    }

    interface MixedDeclarationRepository extends org.springframework.data.repository.Repository<User, Long> {
        OptionalResult<User> findById(Long id);

        java.util.List<User> findAll();
    }
}
