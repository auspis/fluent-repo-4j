package ch.lazymaple.f4j.repo.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.projection.SpelAwareProxyProjectionFactory;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.core.RepositoryMetadata;
import org.springframework.data.repository.core.support.DefaultRepositoryMetadata;

import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.functional.Failure;
import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.FunctionalCrudRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalReadRepository;
import ch.lazymaple.f4j.repo.functional.FunctionalWriteRepository;
import ch.lazymaple.f4j.repo.functional.NotFound;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.functional.Success;
import ch.lazymaple.f4j.repo.mapping.FluentEntityInformation;
import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.sql.dsl.DSL;
import ch.lazymaple.f4j.sql.dsl.DeleteBuilder;
import ch.lazymaple.f4j.sql.dsl.SelectBuilder;

class FluentRepositoryQueryTest {

    interface ReadProbeRepository extends FunctionalReadRepository<User, Long> {
        OptionalResult<User> findByEmail(String email);

        Result<List<User>> findByName(String name);

        Result<List<User>> findByName(String name, Sort sort);

        Result<Stream<User>> findStreamByName(String name);

        Result<Long> countByActive(Boolean active);

        Result<Boolean> existsByEmail(String email);
    }

    interface WriteProbeRepository extends FunctionalWriteRepository<User, Long> {
        Result<Long> deleteByEmail(String email);

        Result<Boolean> deleteByName(String name);
    }

    interface CrudProbeRepository extends FunctionalCrudRepository<User, Long> {
        OptionalResult<User> findByEmail(String email);

        Result<Long> deleteByEmail(String email);
    }

    interface InvalidProbeRepository extends Repository<User, Long> {
        Result<User> findByEmail(String email);

        OptionalResult<java.util.Optional<User>> findByName(String name);

        OptionalResult<List<User>> findByAge(Integer age);

        Result<Set<User>> findByActive(Boolean active);

        Result<Integer> countByActive(Boolean active);

        Result<Long> existsByEmail(String email);

        OptionalResult<Long> deleteByEmail(String email);

        Result<String> deleteByName(String name);

        Success<User> findByPreferences(String preferences);

        Result<Page<User>> findByPlaceOfResidence(String placeOfResidence);
    }

    interface PagedResultProbeRepository extends Repository<User, Long> {
        Result<List<User>> findByName(String name, Pageable pageable);

        Result<List<User>> findByEmail(String email, Pageable pageable, Sort sort);
    }

    interface StandardProbeRepository extends Repository<User, Long> {
        User findByEmail(String email);

        List<User> findAllByName(String name);

        Stream<User> findStreamByName(String name);

        Optional<User> findFirstByEmail(String email);

        long countByActive(Boolean active);

        boolean existsByEmail(String email);

        long deleteByEmail(String email);

        int deleteByName(String name);

        void deleteByActive(Boolean active);

        List<User> findByName(String name, Sort sort);

        List<User> findByName(String name, Pageable pageable);
    }

    interface PageProbeRepository extends Repository<User, Long> {
        Page<User> findByName(String name, Pageable pageable);
    }

    interface SliceProbeRepository extends Repository<User, Long> {
        Slice<User> findByName(String name, Pageable pageable);
    }

    @ParameterizedTest
    @ValueSource(strings = {"findByEmail", "findByName", "countByActive", "existsByEmail"})
    void of_shouldAcceptResultReturnTypes(String methodName) {
        final Class<?> parameterType = "countByActive".equals(methodName) ? Boolean.class : String.class;

        assertDoesNotThrow(() -> queryFor(ReadProbeRepository.class, methodName, parameterType));
    }

    @ParameterizedTest
    @MethodSource("invalidMethods")
    void of_shouldRejectUnsupportedReturnTypes(String methodName, Class<?> parameterType) {
        assertThatThrownBy(() -> queryFor(InvalidProbeRepository.class, methodName, parameterType))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(methodName);
    }

    private static Stream<Arguments> invalidMethods() {
        return Stream.of(
                Arguments.of("findByEmail", String.class),
                Arguments.of("findByName", String.class),
                Arguments.of("findByAge", Integer.class),
                Arguments.of("findByActive", Boolean.class),
                Arguments.of("countByActive", Boolean.class),
                Arguments.of("existsByEmail", String.class),
                Arguments.of("deleteByEmail", String.class),
                Arguments.of("deleteByName", String.class),
                Arguments.of("findByPreferences", String.class),
                Arguments.of("findByPlaceOfResidence", String.class));
    }

    @Test
    void of_shouldDescribePageableResultByItsMethodName() throws Exception {
        final FluentRepositoryQuery<User, Long> query =
                queryFor(PagedResultProbeRepository.class, "findByName", String.class, Pageable.class);

        assertThat(query.getQueryMethod().getName()).isEqualTo("findByName");
    }

    @Test
    void of_shouldRejectPageableWithSort() {
        assertThatThrownBy(() -> queryFor(
                        PagedResultProbeRepository.class, "findByEmail", String.class, Pageable.class, Sort.class))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("must not have a Sort or a Limit");
    }

    @Test
    void execute_shouldReturnFoundForSingleValue() throws Exception {
        final User user = new User("R", "r@test.com").withId(1L);
        final FluentRepositoryQuery<User, Long> query =
                queryFor(ReadProbeRepository.class, "findByEmail", String.class);
        stubRows(query, "find", List.of(user));

        assertThat(query.execute(new Object[] {"r@test.com"})).isEqualTo(new Found<>(user));
    }

    @Test
    void execute_shouldReturnNotFoundForMissingSingleValue() throws Exception {
        final FluentRepositoryQuery<User, Long> query =
                queryFor(ReadProbeRepository.class, "findByEmail", String.class);
        stubRows(query, "find", List.of());

        assertThat(query.execute(new Object[] {"x"})).isEqualTo(new NotFound<>());
    }

    @Test
    void execute_shouldReturnSuccessWithEmptyList() throws Exception {
        final FluentRepositoryQuery<User, Long> query = queryFor(ReadProbeRepository.class, "findByName", String.class);
        stubRows(query, "find", List.of());

        assertThat(query.execute(new Object[] {"x"})).isEqualTo(new Success<>(List.of()));
    }

    @Test
    void execute_shouldReturnDeletedCount() throws Exception {
        final FluentRepositoryQuery<User, Long> query =
                queryFor(WriteProbeRepository.class, "deleteByEmail", String.class);
        stubDelete(query, 3);

        assertThat(query.execute(new Object[] {"x"})).isEqualTo(new Success<>(3L));
    }

    @Test
    void execute_shouldReturnWhetherSomethingWasDeleted() throws Exception {
        final FluentRepositoryQuery<User, Long> query =
                queryFor(WriteProbeRepository.class, "deleteByName", String.class);
        stubDelete(query, 0);

        assertThat(query.execute(new Object[] {"x"})).isEqualTo(new Success<>(false));
    }

    @Test
    @SuppressWarnings("unchecked")
    void execute_shouldReturnFailureOnDatabaseError() throws Exception {
        final FluentRepositoryQuery<User, Long> query =
                queryFor(ReadProbeRepository.class, "findByEmail", String.class);
        final QueryExecutionResources<User> executionResources = mock(QueryExecutionResources.class);
        org.mockito.Mockito.doThrow(new DataAccessResourceFailureException("boom"))
                .when(executionResources)
                .executeWithConnection(any(), any(), eq("find"));
        stubMappedExecutableQuery(query, new ExecutableQuery.EntitySelectQuery<>(mock(SelectBuilder.class)));
        setField(query, "executionResources", executionResources);

        assertThat(query.execute(new Object[] {"x"})).isInstanceOf(Failure.class);
    }

    @Test
    void execute_shouldReturnFailureForUnknownSortProperty() throws Exception {
        final FluentRepositoryQuery<User, Long> query =
                queryFor(ReadProbeRepository.class, "findByName", String.class, Sort.class);

        assertThat(query.execute(new Object[] {"x", Sort.by("password")})).isInstanceOf(Failure.class);
    }

    @Test
    void getQueryMethodReturnsMethodMetadata() throws Exception {
        FluentRepositoryQuery<User, Long> query = queryFor(StandardProbeRepository.class, "findByEmail", String.class);

        assertThat(query.getQueryMethod().getName()).isEqualTo("findByEmail");
    }

    @Test
    void adaptDeleteResultSupportsLongIntegerAndVoid() throws Exception {
        FluentRepositoryQuery<User, Long> longDelete =
                queryFor(StandardProbeRepository.class, "deleteByEmail", String.class);
        FluentRepositoryQuery<User, Long> integerDelete =
                queryFor(StandardProbeRepository.class, "deleteByName", String.class);
        FluentRepositoryQuery<User, Long> voidDelete =
                queryFor(StandardProbeRepository.class, "deleteByActive", Boolean.class);

        Object longResult = invoke(longDelete, "adaptDeleteResult", new Class<?>[] {int.class}, 4);
        Object integerResult = invoke(integerDelete, "adaptDeleteResult", new Class<?>[] {int.class}, 5);
        Object voidResult = invoke(voidDelete, "adaptDeleteResult", new Class<?>[] {int.class}, 1);

        assertThat(longResult).isEqualTo(4L);
        assertThat(integerResult).isEqualTo(5);
        assertThat(voidResult).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void adaptSelectResultSupportsSingleCollectionStreamAndOptional() throws Exception {
        User user = new User("User", "user@test.com").withId(100L);

        FluentRepositoryQuery<User, Long> single = queryFor(StandardProbeRepository.class, "findByEmail", String.class);
        FluentRepositoryQuery<User, Long> collection =
                queryFor(StandardProbeRepository.class, "findAllByName", String.class);
        FluentRepositoryQuery<User, Long> stream =
                queryFor(StandardProbeRepository.class, "findStreamByName", String.class);
        FluentRepositoryQuery<User, Long> optional =
                queryFor(StandardProbeRepository.class, "findFirstByEmail", String.class);

        Object singleFound = invoke(
                single, "adaptSelectResult", new Class<?>[] {List.class, Object[].class}, List.of(user), new Object[0]);
        Object singleEmpty = invoke(
                single, "adaptSelectResult", new Class<?>[] {List.class, Object[].class}, List.of(), new Object[0]);
        Object collectionResult = invoke(
                collection,
                "adaptSelectResult",
                new Class<?>[] {List.class, Object[].class},
                List.of(user),
                new Object[0]);
        Object streamResult = invoke(
                stream, "adaptSelectResult", new Class<?>[] {List.class, Object[].class}, List.of(user), new Object[0]);
        Object optionalFound = invoke(
                optional,
                "adaptSelectResult",
                new Class<?>[] {List.class, Object[].class},
                List.of(user),
                new Object[0]);
        Object optionalEmpty = invoke(
                optional, "adaptSelectResult", new Class<?>[] {List.class, Object[].class}, List.of(), new Object[0]);

        assertThat(singleFound).isEqualTo(user);
        assertThat(singleEmpty).isNull();
        assertThat(collectionResult).isInstanceOf(List.class);
        assertThat((List<User>) collectionResult).containsExactly(user);
        assertThat(streamResult).isInstanceOf(List.class);
        assertThat((List<User>) streamResult).containsExactly(user);
        assertThat(optionalFound).isEqualTo(user);
        assertThat(optionalEmpty).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void adaptSelectResultSupportsPageAndSliceBranches() throws Exception {
        Pageable pageable = PageRequest.of(0, 2);
        User user = new User("P", "p@test.com").withId(44L);

        FluentRepositoryQuery<User, Long> pageQuery =
                queryFor(PageProbeRepository.class, "findByName", String.class, Pageable.class);
        QueryExecutionResources<User> pageExecutionResources = mock(QueryExecutionResources.class);
        doReturn(11L).when(pageExecutionResources).executeWithConnection(any(), any(), eq("count"));
        stubMappedExecutableQuery(pageQuery, new ExecutableQuery.CountQuery<>(mock(SelectBuilder.class)));
        setField(pageQuery, "executionResources", pageExecutionResources);

        Object pageResult = invoke(
                pageQuery,
                "adaptSelectResult",
                new Class<?>[] {List.class, Object[].class},
                List.of(user),
                new Object[] {"name", pageable});

        FluentRepositoryQuery<User, Long> sliceQuery =
                queryFor(SliceProbeRepository.class, "findByName", String.class, Pageable.class);
        Object sliceResult = invoke(
                sliceQuery,
                "adaptSelectResult",
                new Class<?>[] {List.class, Object[].class},
                List.of(user),
                new Object[] {"name", pageable});

        assertThat(pageResult)
                .isInstanceOf(Page.class)
                .extracting(p -> ((Page<?>) p).getTotalElements())
                .isEqualTo(11L);
        assertThat(sliceResult)
                .isInstanceOf(Slice.class)
                .extracting(s -> ((Slice<?>) s).getNumberOfElements())
                .isEqualTo(1);
    }

    @Test
    void sortSupportsSortParameterAndNullFallback() throws Exception {
        FluentRepositoryQuery<User, Long> sortQuery =
                queryFor(StandardProbeRepository.class, "findByName", String.class, Sort.class);
        Sort sort = Sort.by(Sort.Order.asc("email"));

        Object sortResult =
                invoke(sortQuery, "sort", new Class<?>[] {Object[].class}, (Object) new Object[] {"name", sort});
        assertThat(sortResult).isEqualTo(sort);

        FluentRepositoryQuery<User, Long> noSortQuery =
                queryFor(StandardProbeRepository.class, "findByEmail", String.class);
        Object nullSort =
                invoke(noSortQuery, "sort", new Class<?>[] {Object[].class}, (Object) new Object[] {"mail@test.com"});
        assertThat(nullSort).isNull();
    }

    @Test
    void columnNameResolvesKnownProperty() throws Exception {
        FluentRepositoryQuery<User, Long> query = queryFor(StandardProbeRepository.class, "findByEmail", String.class);

        Object resolved = invoke(query, "columnName", new Class<?>[] {String.class}, "placeOfResidence");

        assertThat(resolved).isEqualTo("address");
    }

    @Test
    @SuppressWarnings("unchecked")
    void executeNonFunctionalAdaptsRawListToEntity() throws Exception {
        User user = new User("Exec", "exec@test.com").withId(111L);
        FluentRepositoryQuery<User, Long> query = queryFor(StandardProbeRepository.class, "findByEmail", String.class);
        QueryExecutionResources<User> executionResources = mock(QueryExecutionResources.class);
        SelectBuilder selectBuilder = mock(SelectBuilder.class);

        doReturn(List.of(user)).when(executionResources).executeWithConnection(any(), any(), eq("find"));

        stubMappedExecutableQuery(query, new ExecutableQuery.EntitySelectQuery<>(selectBuilder));
        setField(query, "executionResources", executionResources);

        Object result = query.execute(new Object[] {"exec@test.com"});

        assertThat(result).isEqualTo(user);
    }

    @Test
    void sortAndOrderByClausesUsePageableSort() throws Exception {
        FluentRepositoryQuery<User, Long> query =
                queryFor(StandardProbeRepository.class, "findByName", String.class, Pageable.class);
        Pageable pageable = PageRequest.of(1, 5, Sort.by(Sort.Order.desc("email")));

        Object sortResult =
                invoke(query, "sort", new Class<?>[] {Object[].class}, (Object) new Object[] {"name", pageable});
        Object clauses = invoke(query, "orderByClauses", new Class<?>[] {Sort.class}, sortResult);

        assertThat(sortResult).isInstanceOf(Sort.class);
        assertThat(clauses)
                .asInstanceOf(InstanceOfAssertFactories.LIST)
                .singleElement()
                .extracting(c -> ((OrderByClause) c).direction().name())
                .isEqualTo("DESC");
    }

    @Test
    void pageWindowAndExtractPageableUseRuntimePageable() throws Exception {
        FluentRepositoryQuery<User, Long> query =
                queryFor(StandardProbeRepository.class, "findByName", String.class, Pageable.class);
        Pageable pageable = PageRequest.of(2, 20);

        Object extracted = invoke(
                query, "extractPageable", new Class<?>[] {Object[].class}, (Object) new Object[] {"name", pageable});
        Object pageWindow =
                invoke(query, "pageWindow", new Class<?>[] {Object[].class}, (Object) new Object[] {"name", pageable});

        assertThat(extracted).isEqualTo(pageable);
        assertThat(pageWindow)
                .isInstanceOf(PageWindow.class)
                .extracting(w -> ((PageWindow) w).offset())
                .isEqualTo(40L);
    }

    @Test
    void queryRuntimeParamsCombinesSortAndPageWindow() throws Exception {
        FluentRepositoryQuery<User, Long> query =
                queryFor(StandardProbeRepository.class, "findByName", String.class, Pageable.class);
        Pageable pageable = PageRequest.of(3, 10, Sort.by("name"));

        Object params = invoke(
                query, "queryRuntimeParams", new Class<?>[] {Object[].class}, (Object) new Object[] {"name", pageable});

        assertThat(params).isInstanceOf(QueryRuntimeParams.class);
        QueryRuntimeParams runtimeParams = (QueryRuntimeParams) params;
        assertThat(runtimeParams.runtimeSort()).hasSize(1);
        assertThat(runtimeParams.pageWindow()).isNotNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void adaptAsPageUsesCountQueryForTotal() throws Exception {
        FluentRepositoryQuery<User, Long> query =
                queryFor(PageProbeRepository.class, "findByName", String.class, Pageable.class);
        Pageable pageable = PageRequest.of(1, 2);
        User user = new User("Page", "page@test.com").withId(1L);
        QueryExecutionResources<User> executionResources = mock(QueryExecutionResources.class);
        SelectBuilder selectBuilder = mock(SelectBuilder.class);

        doReturn(7L).when(executionResources).executeWithConnection(any(), any(), eq("count"));

        stubMappedExecutableQuery(query, new ExecutableQuery.CountQuery<>(selectBuilder));
        setField(query, "executionResources", executionResources);

        Object page =
                invoke(query, "adaptAsPage", new Class<?>[] {List.class, Object[].class}, List.of(user), new Object[] {
                    "name", pageable
                });

        assertThat(page)
                .isInstanceOf(Page.class)
                .extracting(p -> ((Page<?>) p).getTotalElements())
                .isEqualTo(7L);
    }

    @Test
    void adaptAsSliceBuildsSliceWithProvidedPageable() throws Exception {
        FluentRepositoryQuery<User, Long> query =
                queryFor(SliceProbeRepository.class, "findByName", String.class, Pageable.class);
        Pageable pageable = PageRequest.of(0, 2);
        User user = new User("Slice", "slice@test.com").withId(2L);

        Object slice =
                invoke(query, "adaptAsSlice", new Class<?>[] {List.class, Object[].class}, List.of(user), new Object[] {
                    "name", pageable
                });

        assertThat(slice)
                .isInstanceOf(Slice.class)
                .extracting(s -> ((Slice<?>) s).getNumberOfElements())
                .isEqualTo(1);
    }

    @SuppressWarnings("unchecked")
    private void stubRows(FluentRepositoryQuery<User, Long> query, String task, List<User> rows) throws Exception {
        final QueryExecutionResources<User> executionResources = mock(QueryExecutionResources.class);
        doReturn(rows).when(executionResources).executeWithConnection(any(), any(), eq(task));
        stubMappedExecutableQuery(query, new ExecutableQuery.EntitySelectQuery<>(mock(SelectBuilder.class)));
        setField(query, "executionResources", executionResources);
    }

    @SuppressWarnings("unchecked")
    private void stubDelete(FluentRepositoryQuery<User, Long> query, int affected) throws Exception {
        final QueryExecutionResources<User> executionResources = mock(QueryExecutionResources.class);
        doReturn(affected).when(executionResources).executeWithConnection(any(), any(), eq("delete"));
        stubMappedExecutableQuery(query, new ExecutableQuery.DeleteQuery<>(mock(DeleteBuilder.class)));
        setField(query, "executionResources", executionResources);
    }

    private FluentRepositoryQuery<User, Long> queryFor(
            Class<?> repositoryInterface, String methodName, Class<?>... parameterTypes) throws Exception {
        Method method = repositoryInterface.getMethod(methodName, parameterTypes);
        RepositoryMetadata metadata = new DefaultRepositoryMetadata(repositoryInterface);
        SpelAwareProxyProjectionFactory projectionFactory = new SpelAwareProxyProjectionFactory();
        FluentEntityInformation<User, Long> entityInformation = new FluentEntityInformation<>(User.class);
        FluentConnectionProvider connectionProvider = mock(FluentConnectionProvider.class);
        DSL dsl = mock(DSL.class);

        return new FluentRepositoryQuery<>(
                method, metadata, projectionFactory, entityInformation, connectionProvider, dsl);
    }

    @SuppressWarnings("unchecked")
    private <R> R invoke(Object target, String methodName, Class<?>[] parameterTypes, Object... args) throws Exception {
        try {
            Method method = target.getClass().getDeclaredMethod(methodName, parameterTypes);
            method.setAccessible(true);
            return (R) method.invoke(target, args);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            throw e;
        }
    }

    @SuppressWarnings("unchecked")
    private void stubMappedExecutableQuery(
            FluentRepositoryQuery<User, Long> query, ExecutableQuery<User> executableQuery) throws Exception {
        Field dslMapperField = query.getClass().getDeclaredField("dslMapper");
        dslMapperField.setAccessible(true);
        Object mapper = dslMapperField.get(query);

        Field buildStrategiesField = mapper.getClass().getDeclaredField("buildStrategies");
        buildStrategiesField.setAccessible(true);
        Function<Object, Object> buildStrategies =
                ignored -> (MappedQueryStrategy<User, Long>) (descriptor, args, runtimeParams) -> executableQuery;
        buildStrategiesField.set(mapper, buildStrategies);
    }

    private void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
