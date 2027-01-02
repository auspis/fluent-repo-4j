package ch.lazymaple.f4j.repo.functional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

class ResultTest {

    private final DataAccessException cause = new DataAccessResourceFailureException("db down");

    @Nested
    class OfSuccess {

        private final Result<String> success = new Success<>("abc");

        @Test
        void map() {
            assertThat(success.map(String::length)).isEqualTo(new Success<>(3));
        }

        @Test
        void flatMap() {
            final Result<Integer> next = success.flatMap(value -> new Success<>(value.length()));

            assertThat(next).isEqualTo(new Success<>(3));
        }

        @Test
        void flatMapOptional() {
            final OptionalResult<Integer> next = success.flatMapOptional(value -> new NotFound<>());

            assertThat(next).isEqualTo(new NotFound<>());
        }

        @Test
        void peek() {
            final List<String> seen = new ArrayList<>();

            success.peek(seen::add);

            assertThat(seen).containsExactly("abc");
        }

        @Test
        void fold() {
            final String folded = success.fold(value -> value, failure -> "failed");

            assertThat(folded).isEqualTo("abc");
        }

        @Test
        void orElseThrow() {
            assertThat(success.orElseThrow()).isEqualTo("abc");
        }

        @Test
        void isSuccess() {
            assertThat(success.isSuccess()).isTrue();
        }

        @Test
        void isFailure() {
            assertThat(success.isFailure()).isFalse();
        }

        @Test
        void rollbackOnFailure() {
            assertThat(success.rollbackOnFailure()).isSameAs(success);
        }

        @Test
        void of_shouldRejectNullValue() {
            assertThatThrownBy(() -> new Success<>(null)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class OfFailure {

        private final Result<String> failure = new Failure<>(cause);

        @Test
        void map() {
            assertThat(failure.map(String::length)).isEqualTo(new Failure<Integer>(cause));
        }

        @Test
        void flatMap() {
            final Result<Integer> next = failure.flatMap(value -> new Success<>(value.length()));

            assertThat(next).isEqualTo(new Failure<Integer>(cause));
        }

        @Test
        void flatMapOptional() {
            final OptionalResult<Integer> next = failure.flatMapOptional(value -> new NotFound<>());

            assertThat(next).isEqualTo(new Failure<Integer>(cause));
        }

        @Test
        void peek() {
            final List<String> seen = new ArrayList<>();

            failure.peek(seen::add);

            assertThat(seen).isEmpty();
        }

        @Test
        void fold() {
            final Throwable folded = failure.fold(value -> null, failed -> failed.cause());

            assertThat(folded).isSameAs(cause);
        }

        @Test
        void orElseThrow() {
            assertThatThrownBy(failure::orElseThrow).isSameAs(cause);
        }

        @Test
        void isSuccess() {
            assertThat(failure.isSuccess()).isFalse();
        }

        @Test
        void isFailure() {
            assertThat(failure.isFailure()).isTrue();
        }

        @Test
        void rollbackOnFailure_shouldDoNothingOutsideTransactionalMethod() {
            assertThat(failure.rollbackOnFailure()).isSameAs(failure);
        }

        @Test
        void of_shouldRejectNullCause() {
            assertThatThrownBy(() -> new Failure<>(null)).isInstanceOf(NullPointerException.class);
        }
    }
}
