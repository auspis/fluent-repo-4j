package ch.lazymaple.f4j.repo.mapping;

import java.time.LocalDate;
import java.time.LocalDateTime;

import ch.lazymaple.f4j.sql.ast.expression.Literal;
import ch.lazymaple.f4j.sql.ast.expression.ScalarExpression;
import ch.lazymaple.f4j.sql.dsl.InsertBuilder;
import ch.lazymaple.f4j.sql.dsl.SupportsWhere;
import ch.lazymaple.f4j.sql.dsl.UpdateBuilder;
import ch.lazymaple.f4j.sql.dsl.WhereConditionBuilder;

/**
 * Bridges the gap between Java's generic {@code Object} values and
 * fluent-sql-4j's typed method overloads ({@code String}, {@code Number},
 * {@code Boolean}, {@code LocalDate}, {@code LocalDateTime}).
 * <p>
 * fluent-sql-4j does not provide {@code eq(Object)} or {@code set(String, Object)}.
 * This helper dispatches at runtime to the correct typed overload.
 * </p>
 */
public final class DslTypeDispatcher {

    private DslTypeDispatcher() {}

    /**
     * The literal of a value.
     *
     * <pre>{@code ScalarExpression name = DslTypeDispatcher.literal("Alice");}</pre>
     *
     * @param value a String, Number, Boolean, LocalDate or LocalDateTime
     */
    public static ScalarExpression literal(Object value) {
        return switch (value) {
            case String s -> Literal.of(s);
            case Number n -> Literal.of(n);
            case Boolean b -> Literal.of(b);
            case LocalDate d -> Literal.of(d);
            case LocalDateTime dt -> Literal.of(dt);
            default -> throw new IllegalArgumentException("Unsupported type: " + value.getClass());
        };
    }

    /**
     * Dispatches {@code column.eq(value)} to the correct typed overload.
     *
     * @param column the column comparator builder
     * @param value  the value to compare (must be String, Number, Boolean, LocalDate, or LocalDateTime)
     * @param <T>    the builder return type
     * @return the builder after applying the eq condition
     */
    public static <T extends SupportsWhere<T>> T eq(WhereConditionBuilder<T> column, Object value) {
        if (value == null) {
            throw new IllegalArgumentException("Unsupported value type for eq(): null."
                    + " Supported types: String, Number, Boolean, LocalDate, LocalDateTime.");
        }
        return switch (value) {
            case String s -> column.eq(s);
            case Number n -> column.eq(n);
            case Boolean b -> column.eq(b);
            case LocalDate d -> column.eq(d);
            case LocalDateTime dt -> column.eq(dt);
            default ->
                throw new IllegalArgumentException("Unsupported value type for eq(): "
                        + value.getClass().getName()
                        + ". Supported types: String, Number, Boolean, LocalDate, LocalDateTime.");
        };
    }

    /**
     * Dispatches {@code insertBuilder.set(column, value)} to the correct typed overload.
     * Null values are skipped (the column will not be included in the INSERT).
     *
     * @param builder    the insert builder
     * @param columnName the column name
     * @param value      the value to set
     * @return the builder after applying set (or unchanged if value is null)
     */
    public static InsertBuilder<?> set(InsertBuilder<?> builder, String columnName, Object value) {
        return switch (value) {
            case null -> builder;
            case String s -> builder.set(columnName, s);
            case Number n -> builder.set(columnName, n);
            case Boolean b -> builder.set(columnName, b);
            case LocalDate d -> builder.set(columnName, d);
            case LocalDateTime dt -> builder.set(columnName, dt);
            default ->
                throw new IllegalArgumentException("Unsupported value type for INSERT set(): "
                        + value.getClass().getName()
                        + " (column: " + columnName + ")."
                        + " Supported types: String, Number, Boolean, LocalDate, LocalDateTime.");
        };
    }

    /**
     * Dispatches {@code updateBuilder.set(column, value)} to the correct typed overload.
     * Null values are skipped (the column will not be included in the UPDATE SET clause).
     *
     * @param builder    the update builder
     * @param columnName the column name
     * @param value      the value to set
     * @return the builder after applying set (or unchanged if value is null)
     */
    public static UpdateBuilder set(UpdateBuilder builder, String columnName, Object value) {
        return switch (value) {
            case null -> builder;
            case String s -> builder.set(columnName, s);
            case Number n -> builder.set(columnName, n);
            case Boolean b -> builder.set(columnName, b);
            case LocalDate d -> builder.set(columnName, d);
            case LocalDateTime dt -> builder.set(columnName, dt);
            default ->
                throw new IllegalArgumentException("Unsupported value type for UPDATE set(): "
                        + value.getClass().getName()
                        + " (column: " + columnName + ")."
                        + " Supported types: String, Number, Boolean, LocalDate, LocalDateTime.");
        };
    }
}
