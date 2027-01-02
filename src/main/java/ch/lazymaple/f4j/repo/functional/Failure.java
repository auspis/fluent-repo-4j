package ch.lazymaple.f4j.repo.functional;

import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

import org.springframework.dao.DataAccessException;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/** An operation that failed, with the exception that Spring would have thrown. */
public record Failure<T>(DataAccessException cause) implements Result<T>, OptionalResult<T> {

    public Failure {
        Objects.requireNonNull(cause, "Failure cause must not be null");
    }

    @Override
    public <U> Failure<U> map(Function<? super T, ? extends U> mapper) {
        return new Failure<>(cause);
    }

    @Override
    public <U> Failure<U> flatMap(Function<? super T, Result<U>> operation) {
        return new Failure<>(cause);
    }

    @Override
    public <U> Failure<U> flatMapOptional(Function<? super T, OptionalResult<U>> operation) {
        return new Failure<>(cause);
    }

    @Override
    public Result<T> orIfNotFound(Supplier<? extends T> supplier) {
        return this;
    }

    @Override
    public Failure<T> peek(Consumer<? super T> consumer) {
        return this;
    }

    @Override
    public <R> R fold(Function<? super T, ? extends R> onSuccess, Function<? super Failure<T>, ? extends R> onFailure) {
        return onFailure.apply(this);
    }

    @Override
    public <R> R fold(
            Function<? super T, ? extends R> onFound,
            Supplier<? extends R> onNotFound,
            Function<? super Failure<T>, ? extends R> onFailure) {
        return onFailure.apply(this);
    }

    @Override
    public T orElseThrow() {
        throw cause;
    }

    @Override
    public boolean isSuccess() {
        return false;
    }

    @Override
    public boolean isFound() {
        return false;
    }

    @Override
    public boolean isNotFound() {
        return false;
    }

    @Override
    public boolean isFailure() {
        return true;
    }

    @Override
    public Failure<T> rollbackOnFailure() {
        try {
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
        } catch (NoTransactionException outsideTransactionalMethod) {
            // There is no @Transactional method to roll back
        }
        return this;
    }
}
