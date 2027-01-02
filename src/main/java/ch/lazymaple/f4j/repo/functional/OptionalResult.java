package ch.lazymaple.f4j.repo.functional;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The outcome of an operation whose value may not exist.
 *
 * <pre>{@code
 * Result<User> saved = functionalUserRepository
 *         .findByEmail("ann@example.com")
 *         .orIfNotFound(() -> new User("Ann", "ann@example.com"))
 *         .flatMap(functionalUserRepository::save);
 * }</pre>
 */
public sealed interface OptionalResult<T> permits Found, NotFound, Failure {

    /** Transforms the value found. As with {@code Optional}, a mapper that returns null gives {@code NotFound}. */
    <U> OptionalResult<U> map(Function<? super T, ? extends U> mapper);

    <U> OptionalResult<U> flatMap(Function<? super T, Result<U>> operation);

    <U> OptionalResult<U> flatMapOptional(Function<? super T, OptionalResult<U>> operation);

    /** Returns a result that has a value: the one found, or the supplied one. A failure stays a failure. */
    Result<T> orIfNotFound(Supplier<? extends T> supplier);

    OptionalResult<T> peek(Consumer<? super T> consumer);

    <R> R fold(
            Function<? super T, ? extends R> onFound,
            Supplier<? extends R> onNotFound,
            Function<? super Failure<T>, ? extends R> onFailure);

    /**
     * Returns the value, or throws: {@code NoSuchElementException} if there is none, the exception of the failure
     * otherwise.
     */
    T orElseThrow();

    boolean isFound();

    boolean isNotFound();

    boolean isFailure();

    /**
     * Makes the {@code @Transactional} method that returns a failure roll back, and return it.
     *
     * @see Result#rollbackOnFailure()
     */
    OptionalResult<T> rollbackOnFailure();
}
