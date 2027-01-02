package ch.lazymaple.f4j.repo.query;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import ch.lazymaple.f4j.repo.mapping.DslTypeDispatcher;
import ch.lazymaple.f4j.repo.mapping.PropertyMetadataProvider;
import ch.lazymaple.f4j.repo.query.PredicateDescriptor.CompositePredicateDescriptor;
import ch.lazymaple.f4j.repo.query.PredicateDescriptor.NullPredicateDescriptor;
import ch.lazymaple.f4j.repo.query.PredicateDescriptor.PropertyPredicateDescriptor;
import ch.lazymaple.f4j.sql.ast.expression.ColumnReference;
import ch.lazymaple.f4j.sql.ast.expression.ScalarExpression;
import ch.lazymaple.f4j.sql.ast.expression.ValueExpression;
import ch.lazymaple.f4j.sql.ast.function.UnaryString;
import ch.lazymaple.f4j.sql.ast.predicate.AndOr;
import ch.lazymaple.f4j.sql.ast.predicate.Between;
import ch.lazymaple.f4j.sql.ast.predicate.Comparison;
import ch.lazymaple.f4j.sql.ast.predicate.In;
import ch.lazymaple.f4j.sql.ast.predicate.IsNotNull;
import ch.lazymaple.f4j.sql.ast.predicate.IsNull;
import ch.lazymaple.f4j.sql.ast.predicate.Like;
import ch.lazymaple.f4j.sql.ast.predicate.Not;
import ch.lazymaple.f4j.sql.ast.predicate.NullPredicate;
import ch.lazymaple.f4j.sql.ast.predicate.Predicate;

/**
 * Maps a {@link PredicateDescriptor} tree into the corresponding fluent-sql-4j
 * {@link Predicate} AST.
 *
 * <p>This class centralises the translation logic that was previously embedded
 * inside each {@code PredicateDescriptor} implementation, keeping the descriptor
 * hierarchy as pure data carriers.
 */
public class PredicateDescriptorMapper {

    public Predicate map(
            PredicateDescriptor descriptor, PropertyMetadataProvider<?, ?> metadataProvider, Object[] args) {
        return switch (descriptor) {
            case PropertyPredicateDescriptor d -> mapProperty(d, metadataProvider, args);
            case CompositePredicateDescriptor d -> mapComposite(d, metadataProvider, args);
            case NullPredicateDescriptor d -> new NullPredicate();
        };
    }

    private Predicate mapProperty(
            PropertyPredicateDescriptor descriptor, PropertyMetadataProvider<?, ?> metadataProvider, Object[] args) {
        String column = metadataProvider.resolveColumn(descriptor.name());
        ColumnReference colRef = ColumnReference.of(null, column);

        return switch (descriptor.operator()) {
            case EQUALS -> buildEquals(descriptor, colRef, args);
            case NOT_EQUALS -> buildNotEquals(descriptor, colRef, args);
            case LESS_THAN -> Comparison.lt(colRef, DslTypeDispatcher.literal(args[descriptor.paramIndex()]));
            case LESS_THAN_EQUAL -> Comparison.lte(colRef, DslTypeDispatcher.literal(args[descriptor.paramIndex()]));
            case GREATER_THAN -> Comparison.gt(colRef, DslTypeDispatcher.literal(args[descriptor.paramIndex()]));
            case GREATER_THAN_EQUAL -> Comparison.gte(colRef, DslTypeDispatcher.literal(args[descriptor.paramIndex()]));
            case BETWEEN -> buildBetween(descriptor, colRef, args);
            case IS_NULL -> new IsNull(colRef);
            case IS_NOT_NULL -> new IsNotNull(colRef);
            case LIKE -> buildLike(descriptor, colRef, args, "like");
            case NOT_LIKE -> new Not(buildLike(descriptor, colRef, args, "like"));
            case STARTING_WITH -> buildLike(descriptor, colRef, args, "starting");
            case ENDING_WITH -> buildLike(descriptor, colRef, args, "ending");
            case CONTAINING -> buildLike(descriptor, colRef, args, "containing");
            case NOT_CONTAINING -> new Not(buildLike(descriptor, colRef, args, "containing"));
            case IN -> buildIn(descriptor, colRef, args);
            case NOT_IN -> new Not(buildIn(descriptor, colRef, args));
            case TRUE -> Comparison.eq(colRef, DslTypeDispatcher.literal(Boolean.TRUE));
            case FALSE -> Comparison.eq(colRef, DslTypeDispatcher.literal(Boolean.FALSE));
        };
    }

    private Predicate mapComposite(
            CompositePredicateDescriptor descriptor, PropertyMetadataProvider<?, ?> metadataProvider, Object[] args) {
        if (descriptor.children().isEmpty()) {
            return new NullPredicate();
        }

        List<Predicate> predicates = new ArrayList<>();
        for (PredicateDescriptor child : descriptor.children()) {
            Predicate p = map(child, metadataProvider, args);
            if (p instanceof NullPredicate) {
                continue;
            }
            predicates.add(p);
        }

        if (predicates.isEmpty()) {
            return new NullPredicate();
        }

        return descriptor.type() == CompositePredicateDescriptor.CompositeType.AND
                ? AndOr.and(predicates)
                : AndOr.or(predicates);
    }

    // ---- Property helpers ----

    private Predicate buildEquals(PropertyPredicateDescriptor descriptor, ColumnReference colRef, Object[] args) {
        Object value = args[descriptor.paramIndex()];
        if (descriptor.ignoreCase() && value instanceof String strValue) {
            ScalarExpression lhsLower = UnaryString.lower(colRef);
            ScalarExpression rhsLower = DslTypeDispatcher.literal(strValue.toLowerCase());
            return Comparison.eq(lhsLower, rhsLower);
        }
        return Comparison.eq(colRef, DslTypeDispatcher.literal(value));
    }

    private Predicate buildNotEquals(PropertyPredicateDescriptor descriptor, ColumnReference colRef, Object[] args) {
        Object value = args[descriptor.paramIndex()];
        if (descriptor.ignoreCase() && value instanceof String strValue) {
            ScalarExpression lhsLower = UnaryString.lower(colRef);
            ScalarExpression rhsLower = DslTypeDispatcher.literal(strValue.toLowerCase());
            return Comparison.ne(lhsLower, rhsLower);
        }
        return Comparison.ne(colRef, DslTypeDispatcher.literal(value));
    }

    private Predicate buildBetween(PropertyPredicateDescriptor descriptor, ColumnReference colRef, Object[] args) {
        ScalarExpression start = DslTypeDispatcher.literal(args[descriptor.paramIndex()]);
        ScalarExpression end = DslTypeDispatcher.literal(args[descriptor.paramIndex() + 1]);
        return new Between(colRef, start, end);
    }

    private Like buildLike(
            PropertyPredicateDescriptor descriptor, ColumnReference colRef, Object[] args, String variant) {
        Object rawValue = args[descriptor.paramIndex()];
        String value = rawValue != null ? rawValue.toString() : "";
        String pattern = applyLikeWildcards(value, variant);

        if (descriptor.ignoreCase()) {
            return new Like(UnaryString.lower(colRef), pattern.toLowerCase());
        }
        return new Like(colRef, pattern);
    }

    private static String applyLikeWildcards(String value, String variant) {
        return switch (variant) {
            case "starting" -> value + "%";
            case "ending" -> "%" + value;
            case "containing" -> "%" + value + "%";
            default -> value;
        };
    }

    private Predicate buildIn(PropertyPredicateDescriptor descriptor, ColumnReference colRef, Object[] args) {
        Object rawArg = args[descriptor.paramIndex()];
        List<ValueExpression> values = new ArrayList<>();

        if (rawArg instanceof Collection<?> coll) {
            for (Object item : coll) {
                values.add(DslTypeDispatcher.literal(item));
            }
        } else if (rawArg instanceof Iterable<?> iter) {
            for (Object item : iter) {
                values.add(DslTypeDispatcher.literal(item));
            }
        } else if (rawArg != null && rawArg.getClass().isArray()) {
            for (Object item : (Object[]) rawArg) {
                values.add(DslTypeDispatcher.literal(item));
            }
        } else if (rawArg != null) {
            values.add(DslTypeDispatcher.literal(rawArg));
        }

        return new In(colRef, values);
    }
}
