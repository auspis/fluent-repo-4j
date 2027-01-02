package ch.lazymaple.f4j.repo.functional;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** A value that exists. */
public record Found<T>(T value) implements OptionalResult<T> {

    public Found {
        if (value == null) {
            throw new IllegalArgumentException("Found value must not be null");
        }
    }

    @Override
    public <U> OptionalResult<U> map(Function<? super T, ? extends U> mapper) {
        U mapped = mapper.apply(value);
        return mapped == null ? new NotFound<>() : new Found<>(mapped);
    }

    @Override
    public <U> OptionalResult<U> flatMap(Function<? super T, Result<U>> operation) {
        return operation.apply(value).<OptionalResult<U>>fold(Found::new, failure -> new Failure<>(failure.cause()));
    }

    @Override
    public <U> OptionalResult<U> flatMapOptional(Function<? super T, OptionalResult<U>> operation) {
        return operation.apply(value);
    }

    @Override
    public Result<T> orIfNotFound(Supplier<? extends T> supplier) {
        return new Success<>(value);
    }

    @Override
    public OptionalResult<T> peek(Consumer<? super T> consumer) {
        consumer.accept(value);
        return this;
    }

    @Override
    public <R> R fold(
            Function<? super T, ? extends R> onFound,
            Supplier<? extends R> onNotFound,
            Function<? super Failure<T>, ? extends R> onFailure) {
        return onFound.apply(value);
    }

    @Override
    public T orElseThrow() {
        return value;
    }

    @Override
    public boolean isFound() {
        return true;
    }

    @Override
    public boolean isNotFound() {
        return false;
    }

    @Override
    public boolean isFailure() {
        return false;
    }

    @Override
    public OptionalResult<T> rollbackOnFailure() {
        return this;
    }
}
