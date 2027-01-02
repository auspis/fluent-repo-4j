package ch.lazymaple.f4j.repo.functional;

import java.util.function.Consumer;
import java.util.function.Function;

/** The value of an operation that succeeded. */
public record Success<T>(T value) implements Result<T> {

    public Success {
        if (value == null) {
            throw new IllegalArgumentException("Success value must not be null");
        }
    }

    @Override
    public <U> Result<U> map(Function<? super T, ? extends U> mapper) {
        return new Success<>(mapper.apply(value));
    }

    @Override
    public <U> Result<U> flatMap(Function<? super T, Result<U>> operation) {
        return operation.apply(value);
    }

    @Override
    public <U> OptionalResult<U> flatMapOptional(Function<? super T, OptionalResult<U>> operation) {
        return operation.apply(value);
    }

    @Override
    public Result<T> peek(Consumer<? super T> consumer) {
        consumer.accept(value);
        return this;
    }

    @Override
    public <R> R fold(Function<? super T, ? extends R> onSuccess, Function<? super Failure<T>, ? extends R> onFailure) {
        return onSuccess.apply(value);
    }

    @Override
    public T orElseThrow() {
        return value;
    }

    @Override
    public boolean isSuccess() {
        return true;
    }

    @Override
    public boolean isFailure() {
        return false;
    }

    @Override
    public Result<T> rollbackOnFailure() {
        return this;
    }
}
