package ch.lazymaple.f4j.repo.connection;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

import ch.lazymaple.f4j.repo.functional.Failure;
import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.functional.Success;

class FailureHandlerTest {

    private final FluentConnectionProvider connectionProvider = Mockito.mock(FluentConnectionProvider.class);
    private final FailureHandler failureHandler = new FailureHandler(connectionProvider);
    private final DataAccessException cause = new DataAccessResourceFailureException("db down");

    @Test
    void attempt() {
        final Result<String> result = failureHandler.attempt(() -> new Success<>("ok"));

        assertThat(result).isEqualTo(new Success<>("ok"));
    }

    @Test
    void attempt_shouldNotMarkTransactionOnSuccess() {
        failureHandler.attempt(() -> new Success<>("ok"));

        Mockito.verifyNoInteractions(connectionProvider);
    }

    @Test
    void attempt_shouldTurnDataAccessExceptionIntoFailure() {
        final Result<String> result = failureHandler.attempt(() -> {
            throw cause;
        });

        assertThat(result).isEqualTo(new Failure<String>(cause));
    }

    @Test
    void attemptOptional() {
        final OptionalResult<String> result = failureHandler.attemptOptional(() -> new Found<>("ok"));

        assertThat(result).isEqualTo(new Found<>("ok"));
    }

    @Test
    void attemptOptional_shouldTurnDataAccessExceptionIntoFailure() {
        final OptionalResult<String> result = failureHandler.attemptOptional(() -> {
            throw cause;
        });

        assertThat(result).isEqualTo(new Failure<String>(cause));
    }

    @Test
    void handle_shouldMarkTransactionForRollback() {
        failureHandler.handle(cause);

        Mockito.verify(connectionProvider).setRollbackOnly();
    }
}
