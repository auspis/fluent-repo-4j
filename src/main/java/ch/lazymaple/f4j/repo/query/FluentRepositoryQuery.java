package ch.lazymaple.f4j.repo.query;

import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.Stream;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.SliceImpl;
import org.springframework.data.domain.Sort;
import org.springframework.data.projection.ProjectionFactory;
import org.springframework.data.repository.core.RepositoryMetadata;
import org.springframework.data.repository.query.QueryMethod;
import org.springframework.data.repository.query.RepositoryQuery;
import org.springframework.jdbc.support.SQLExceptionSubclassTranslator;

import ch.lazymaple.f4j.repo.connection.FailureHandler;
import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.NotFound;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.functional.Success;
import ch.lazymaple.f4j.repo.mapping.FluentEntityInformation;
import ch.lazymaple.f4j.repo.mapping.FluentEntityRowMapper;
import ch.lazymaple.f4j.repo.mapping.PropertyMetadataProvider;
import ch.lazymaple.f4j.sql.ast.query.Sorting;
import ch.lazymaple.f4j.sql.dsl.DSL;

/**
 * {@link RepositoryQuery} implementation for dynamic query methods derived from
 * Spring Data method names (e.g. {@code findByEmailAndName}).
 *
 * <p>Instances are created once per repository method by
 * {@link FluentQueryLookupStrategy} and hold a cached {@link QueryDescriptor}.
 * At execution time ({@link #execute(Object[])}) the mapper produces an
 * {@link ExecutableQuery} which carries the correct SQL operation;
 * this class then executes it and adapts the raw result to the method's
 * declared return type.
 *
 * @param <T>  entity type
 * @param <ID> identifier type
 */
public class FluentRepositoryQuery<T, ID> implements RepositoryQuery {

    private final QueryMethod queryMethod;
    private final QueryDescriptor descriptor;
    private final QueryDescriptorToDslMapper<T, ID> dslMapper;
    private final QueryExecutionResources<T> executionResources;
    private final PropertyMetadataProvider<T, ID> metadataProvider;
    private final BiFunction<Object, Object[], Object> returnAdapter;
    private final Function<DataAccessException, Object> errorAdapter;

    @SuppressWarnings("this-escape")
    public FluentRepositoryQuery(
            Method method,
            RepositoryMetadata metadata,
            ProjectionFactory projectionFactory,
            FluentEntityInformation<T, ID> entityInformation,
            FluentConnectionProvider connectionProvider,
            DSL dsl) {
        this.queryMethod = describe(method, metadata, projectionFactory);
        this.executionResources = new QueryExecutionResources<>(
                connectionProvider,
                new FluentEntityRowMapper<>(entityInformation),
                new SQLExceptionSubclassTranslator());

        PropertyMetadataProvider<T, ID> metaProvider = new PropertyMetadataProvider<>(entityInformation);
        this.metadataProvider = metaProvider;
        this.dslMapper = new QueryDescriptorToDslMapper<>(dsl, metaProvider);

        // Build and cache the descriptor at construction time
        this.descriptor = PartTreeAdapter.adapt(method, metadata.getDomainType());

        // The return type decides how results and errors reach the caller
        FailureHandler failureHandler = new FailureHandler(connectionProvider);
        Class<?> returnType = method.getReturnType();
        if (returnType == Result.class) {
            Class<?> innerType = resolveInnerType(method);
            validateResultType(method, innerType);
            this.returnAdapter = (rawResult, args) -> new Success<>(adaptValue(rawResult, args, innerType));
            this.errorAdapter = failureHandler::handle;
        } else if (returnType == OptionalResult.class) {
            validateOptionalResultType(method, resolveInnerType(method));
            this.returnAdapter = (rawResult, args) -> adaptOptional(rawResult);
            this.errorAdapter = failureHandler::handle;
        } else {
            if (Result.class.isAssignableFrom(returnType) || OptionalResult.class.isAssignableFrom(returnType)) {
                throw new IllegalStateException(
                        "Declare the return type as Result or OptionalResult: " + method.toGenericString());
            }
            this.returnAdapter = this::adaptReturnType;
            this.errorAdapter = error -> {
                throw error;
            };
        }
    }

    private void validateResultType(Method method, Class<?> innerType) {
        boolean supported = switch (descriptor.operation()) {
            case FIND -> isSequenceType(innerType) || isPageType(innerType) && takes(method, Pageable.class);
            case COUNT -> innerType == Long.class;
            case EXISTS -> innerType == Boolean.class;
            case DELETE -> innerType == Long.class || innerType == Integer.class || innerType == Boolean.class;
        };
        if (!supported) {
            throw new IllegalStateException("Unsupported Result type in " + method.toGenericString()
                    + ". A find-derived method returns Result<List<T>> or Result<Stream<T>>, Result<Page<T>> or"
                    + " Result<Slice<T>> with a Pageable, or OptionalResult<T> for a single value; count returns Result<Long>,"
                    + " exists Result<Boolean>, delete Result<Long>, Result<Integer> or Result<Boolean>.");
        }
    }

    private void validateOptionalResultType(Method method, Class<?> innerType) {
        if (descriptor.operation() != QueryOperation.FIND
                || isSequenceType(innerType)
                || isPageType(innerType)
                || innerType == Optional.class) {
            throw new IllegalStateException("OptionalResult is supported only for find-derived methods with a single"
                    + " value, such as OptionalResult<User>: " + method.toGenericString());
        }
    }

    private static boolean isPageType(Class<?> type) {
        return type == Page.class || type == Slice.class;
    }

    private static boolean isSequenceType(Class<?> type) {
        return type == List.class || type == Collection.class || type == Iterable.class || type == Stream.class;
    }

    // Deprecated in Spring Data 4, still the one that Spring Boot 3.5 offers
    @SuppressWarnings("deprecation")
    private static QueryMethod describe(Method method, RepositoryMetadata metadata, ProjectionFactory factory) {
        Class<?> returnType = method.getReturnType();
        if ((returnType != Result.class && returnType != OptionalResult.class) || !takes(method, Pageable.class)) {
            return new QueryMethod(method, metadata, factory);
        }
        // Spring Data accepts a Pageable only with its own return types, so it is given a method that returns one of
        // them. This leaves to us the check that it would make on the other parameters
        if (takes(method, Sort.class) || takes(method, Limit.class)) {
            throw new IllegalStateException(
                    "A method with a Pageable parameter must not have a Sort or a Limit: " + method.toGenericString());
        }
        return new QueryMethod(PageableShape.class.getDeclaredMethods()[0], metadata, factory) {
            @Override
            public String getName() {
                return method.getName();
            }
        };
    }

    private static boolean takes(Method method, Class<?> parameterType) {
        return Arrays.stream(method.getParameterTypes()).anyMatch(parameterType::isAssignableFrom);
    }

    private static Class<?> resolveInnerType(Method method) {
        if (method.getGenericReturnType() instanceof ParameterizedType pt) {
            Type innerType = pt.getActualTypeArguments()[0];
            if (innerType instanceof ParameterizedType innerPt) {
                return (Class<?>) innerPt.getRawType();
            }
            if (innerType instanceof Class<?> clazz) {
                return clazz;
            }
        }
        return Object.class;
    }

    @Override
    public Object execute(Object[] parameters) {
        Object[] args = parameters != null ? parameters : new Object[0];
        try {
            QueryRuntimeParams runtimeParams = queryRuntimeParams(args);
            ExecutableQuery<T> executable = dslMapper.map(descriptor, args, runtimeParams);
            Object rawResult = executable.execute(executionResources);
            return returnAdapter.apply(rawResult, args);
        } catch (DataAccessException e) {
            return errorAdapter.apply(e);
        }
    }

    @Override
    public QueryMethod getQueryMethod() {
        return queryMethod;
    }

    // ---- Return-type adaptation ----

    @SuppressWarnings("unchecked")
    private Object adaptReturnType(Object rawResult, Object[] args) {
        if (rawResult instanceof Long || rawResult instanceof Boolean) {
            return rawResult;
        }
        if (rawResult instanceof Integer affected) {
            return adaptDeleteResult(affected);
        }
        List<T> results = (List<T>) rawResult;
        return adaptSelectResult(results, args);
    }

    private Object adaptDeleteResult(int affected) {
        Class<?> returnType = queryMethod.getReturnedObjectType();
        if (long.class.equals(returnType) || Long.class.equals(returnType)) {
            return (long) affected;
        }
        if (int.class.equals(returnType) || Integer.class.equals(returnType)) {
            return affected;
        }
        return null; // void
    }

    private Object adaptSelectResult(List<T> results, Object[] args) {
        Class<?> returnType = queryMethod.getReturnedObjectType();

        if (queryMethod.isPageQuery()) {
            return adaptAsPage(results, args);
        }
        if (queryMethod.isSliceQuery()) {
            return adaptAsSlice(results, args);
        }
        if (queryMethod.isCollectionQuery() || queryMethod.isStreamQuery()) {
            if (Stream.class.isAssignableFrom(returnType)) {
                return results.stream();
            }
            return results;
        }
        if (Optional.class.isAssignableFrom(returnType)) {
            return results.isEmpty() ? Optional.empty() : Optional.of(results.get(0));
        }
        return results.isEmpty() ? null : results.get(0);
    }

    // ---- Functional return-type adaptation ----

    @SuppressWarnings("unchecked")
    private Object adaptValue(Object rawResult, Object[] args, Class<?> innerType) {
        if (rawResult instanceof Integer affected) {
            if (innerType == Long.class) {
                return (long) affected;
            }
            return innerType == Boolean.class ? (Object) (affected > 0) : affected;
        }
        if (rawResult instanceof List<?>) {
            List<T> results = (List<T>) rawResult;
            if (innerType == Page.class) {
                return adaptAsPage(results, args);
            }
            if (innerType == Slice.class) {
                return adaptAsSlice(results, args);
            }
            return innerType == Stream.class ? results.stream() : results;
        }
        return rawResult;
    }

    private Object adaptOptional(Object rawResult) {
        List<?> results = (List<?>) rawResult;
        return results.isEmpty() ? new NotFound<>() : new Found<>(results.get(0));
    }

    private Page<T> adaptAsPage(List<T> content, Object[] args) {
        Pageable pageable = extractPageable(args);
        Pageable effectivePageable = pageable != null ? pageable : Pageable.unpaged();

        QueryDescriptor countDescriptor = new QueryDescriptor(
                QueryOperation.COUNT,
                descriptor.distinct(),
                null,
                descriptor.predicateDescriptor(),
                List.of(),
                descriptor.pageableParamIndex(),
                descriptor.sortParamIndex());

        ExecutableQuery<T> countQuery = dslMapper.map(countDescriptor, args, QueryRuntimeParams.empty());
        long total = (long) countQuery.execute(executionResources);

        return new PageImpl<>(content, effectivePageable, total);
    }

    private Slice<T> adaptAsSlice(List<T> content, Object[] args) {
        Pageable pageable = extractPageable(args);
        Pageable effectivePageable = pageable != null ? pageable : Pageable.unpaged();
        return new SliceImpl<>(content, effectivePageable, false);
    }

    private Pageable extractPageable(Object[] parameters) {
        if (descriptor.pageableParamIndex() >= 0
                && parameters != null
                && parameters.length > descriptor.pageableParamIndex()) {
            Object arg = parameters[descriptor.pageableParamIndex()];
            if (arg instanceof Pageable p) {
                return p;
            }
        }
        return null;
    }

    private QueryRuntimeParams queryRuntimeParams(Object[] args) {
        Sort runtimeSort = sort(args);
        List<OrderByClause> sortClauses = orderByClauses(runtimeSort);
        PageWindow pageWindow = pageWindow(args);
        return new QueryRuntimeParams(sortClauses, pageWindow);
    }

    private Sort sort(Object[] args) {
        if (descriptor.pageableParamIndex() >= 0 && args.length > descriptor.pageableParamIndex()) {
            Object arg = args[descriptor.pageableParamIndex()];
            if (arg instanceof Pageable p) {
                return p.getSort();
            }
        }
        if (descriptor.sortParamIndex() >= 0 && args.length > descriptor.sortParamIndex()) {
            Object arg = args[descriptor.sortParamIndex()];
            if (arg instanceof Sort s) {
                return s;
            }
        }
        return null;
    }

    private List<OrderByClause> orderByClauses(Sort sort) {
        if (sort == null || sort.isUnsorted()) {
            return List.of();
        }
        List<OrderByClause> clauses = new ArrayList<>();
        for (Sort.Order order : sort) {
            String column = columnName(order.getProperty());
            Sorting.SortOrder direction = order.isAscending() ? Sorting.SortOrder.ASC : Sorting.SortOrder.DESC;
            clauses.add(new OrderByClause(column, direction));
        }
        return clauses;
    }

    private PageWindow pageWindow(Object[] args) {
        Pageable pageable = extractPageable(args);
        if (pageable != null && pageable.isPaged()) {
            return new PageWindow(pageable.getPageSize(), pageable.getOffset());
        }
        return null;
    }

    private String columnName(String propertyOrColumn) {
        try {
            return metadataProvider.resolveColumn(propertyOrColumn);
        } catch (IllegalArgumentException e) {
            throw new InvalidDataAccessApiUsageException(e.getMessage(), e);
        }
    }

    private interface PageableShape {
        List<Object> query(Pageable pageable);
    }
}
