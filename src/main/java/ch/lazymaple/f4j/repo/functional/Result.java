package ch.lazymaple.f4j.repo.functional;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The outcome of an operation that has a value unless the database fails.
 *
 * <pre>{@code
 * Result<Long> count = functionalUserRepository.count();
 * long total = count.fold(found -> found, failure -> -1L);
 * }</pre>
 */
public sealed interface Result<T> permits Success, Failure {

    <U> Result<U> map(Function<? super T, ? extends U> mapper);

    <U> Result<U> flatMap(Function<? super T, Result<U>> operation);

    <U> OptionalResult<U> flatMapOptional(Function<? super T, OptionalResult<U>> operation);

    Result<T> peek(Consumer<? super T> consumer);

    <R> R fold(Function<? super T, ? extends R> onSuccess, Function<? super Failure<T>, ? extends R> onFailure);

    /** Returns the value, or throws the exception of the failure. */
    T orElseThrow();

    boolean isSuccess();

    boolean isFailure();

    /**
     * Makes the {@code @Transactional} method that returns a failure roll back, and return it.
     *
     * <pre>{@code
     * Result<User> saved = functionalUserRepository.save(user).rollbackOnFailure();
     * }</pre>
     *
     * <p>A failure marks its transaction to be rolled back anyway: without this call, the method that started it
     * throws {@code UnexpectedRollbackException}. It acts on the innermost {@code @Transactional} method, not on a
     * {@code TransactionTemplate}, and outside such a method it does nothing.
     */
    Result<T> rollbackOnFailure();
}
