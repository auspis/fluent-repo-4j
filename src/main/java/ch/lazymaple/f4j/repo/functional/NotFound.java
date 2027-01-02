package ch.lazymaple.f4j.repo.functional;

import java.util.NoSuchElementException;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** The absence of a value. */
public record NotFound<T>() implements OptionalResult<T> {

    @Override
    public <U> OptionalResult<U> map(Function<? super T, ? extends U> mapper) {
        return new NotFound<>();
    }

    @Override
    public <U> OptionalResult<U> flatMap(Function<? super T, Result<U>> operation) {
        return new NotFound<>();
    }

    @Override
    public <U> OptionalResult<U> flatMapOptional(Function<? super T, OptionalResult<U>> operation) {
        return new NotFound<>();
    }

    @Override
    public Result<T> orIfNotFound(Supplier<? extends T> supplier) {
        return new Success<>(supplier.get());
    }

    @Override
    public OptionalResult<T> peek(Consumer<? super T> consumer) {
        return this;
    }

    @Override
    public <R> R fold(
            Function<? super T, ? extends R> onFound,
            Supplier<? extends R> onNotFound,
            Function<? super Failure<T>, ? extends R> onFailure) {
        return onNotFound.get();
    }

    @Override
    public T orElseThrow() {
        throw new NoSuchElementException("No result found");
    }

    @Override
    public boolean isFound() {
        return false;
    }

    @Override
    public boolean isNotFound() {
        return true;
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
