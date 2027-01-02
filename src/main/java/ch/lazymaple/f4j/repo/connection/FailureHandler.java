package ch.lazymaple.f4j.repo.connection;

import java.util.function.Supplier;

import org.springframework.dao.DataAccessException;

import ch.lazymaple.f4j.repo.functional.Failure;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;

/** Turns the database errors of the operations on one datasource into failures that roll their transaction back. */
public class FailureHandler {

    private final FluentConnectionProvider connectionProvider;

    public FailureHandler(FluentConnectionProvider connectionProvider) {
        this.connectionProvider = connectionProvider;
    }

    public <T> Result<T> attempt(Supplier<Result<T>> operation) {
        try {
            return operation.get();
        } catch (DataAccessException e) {
            return handle(e);
        }
    }

    public <T> OptionalResult<T> attemptOptional(Supplier<OptionalResult<T>> operation) {
        try {
            return operation.get();
        } catch (DataAccessException e) {
            return handle(e);
        }
    }

    public <T> Failure<T> handle(DataAccessException cause) {
        connectionProvider.setRollbackOnly();
        return new Failure<>(cause);
    }
}
