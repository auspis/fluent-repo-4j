package ch.lazymaple.f4j.repo.functional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;

class OptionalResultTest {

    private final DataAccessException cause = new DataAccessResourceFailureException("db down");

    @Nested
    class OfFound {

        private final OptionalResult<String> found = new Found<>("abc");

        @Test
        void map() {
            assertThat(found.map(String::length)).isEqualTo(new Found<>(3));
        }

        @Test
        void map_shouldReturnNotFoundForNullValue() {
            assertThat(found.map(value -> null)).isEqualTo(new NotFound<>());
        }

        @Test
        void flatMap() {
            final OptionalResult<Integer> next = found.flatMap(value -> new Success<>(value.length()));

            assertThat(next).isEqualTo(new Found<>(3));
        }

        @Test
        void flatMap_shouldKeepFailureOfOperation() {
            final OptionalResult<Integer> next = found.flatMap(value -> new Failure<>(cause));

            assertThat(next).isEqualTo(new Failure<Integer>(cause));
        }

        @Test
        void flatMapOptional() {
            final OptionalResult<Integer> next = found.flatMapOptional(value -> new NotFound<>());

            assertThat(next).isEqualTo(new NotFound<>());
        }

        @Test
        void orIfNotFound() {
            assertThat(found.orIfNotFound(() -> "other")).isEqualTo(new Success<>("abc"));
        }

        @Test
        void peek() {
            final List<String> seen = new ArrayList<>();

            found.peek(seen::add);

            assertThat(seen).containsExactly("abc");
        }

        @Test
        void fold() {
            final String folded = found.fold(value -> value, () -> "missing", failure -> "failed");

            assertThat(folded).isEqualTo("abc");
        }

        @Test
        void orElseThrow() {
            assertThat(found.orElseThrow()).isEqualTo("abc");
        }

        @Test
        void isFound() {
            assertThat(found.isFound()).isTrue();
        }

        @Test
        void isNotFound() {
            assertThat(found.isNotFound()).isFalse();
        }

        @Test
        void isFailure() {
            assertThat(found.isFailure()).isFalse();
        }

        @Test
        void rollbackOnFailure() {
            assertThat(found.rollbackOnFailure()).isSameAs(found);
        }

        @Test
        void of_shouldRejectNullValue() {
            assertThatThrownBy(() -> new Found<>(null)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class OfNotFound {

        private final OptionalResult<String> notFound = new NotFound<>();

        @Test
        void map() {
            assertThat(notFound.map(String::length)).isEqualTo(new NotFound<>());
        }

        @Test
        void flatMap() {
            final OptionalResult<Integer> next = notFound.flatMap(value -> new Success<>(value.length()));

            assertThat(next).isEqualTo(new NotFound<>());
        }

        @Test
        void flatMapOptional() {
            final OptionalResult<Integer> next = notFound.flatMapOptional(value -> new Found<>(1));

            assertThat(next).isEqualTo(new NotFound<>());
        }

        @Test
        void orIfNotFound() {
            assertThat(notFound.orIfNotFound(() -> "other")).isEqualTo(new Success<>("other"));
        }

        @Test
        void peek() {
            final List<String> seen = new ArrayList<>();

            notFound.peek(seen::add);

            assertThat(seen).isEmpty();
        }

        @Test
        void fold() {
            final String folded = notFound.fold(value -> value, () -> "missing", failure -> "failed");

            assertThat(folded).isEqualTo("missing");
        }

        @Test
        void orElseThrow() {
            assertThatThrownBy(notFound::orElseThrow).isInstanceOf(NoSuchElementException.class);
        }

        @Test
        void isFound() {
            assertThat(notFound.isFound()).isFalse();
        }

        @Test
        void isNotFound() {
            assertThat(notFound.isNotFound()).isTrue();
        }

        @Test
        void isFailure() {
            assertThat(notFound.isFailure()).isFalse();
        }

        @Test
        void rollbackOnFailure() {
            assertThat(notFound.rollbackOnFailure()).isSameAs(notFound);
        }
    }

    @Nested
    class OfFailure {

        private final OptionalResult<String> failure = new Failure<>(cause);

        @Test
        void map() {
            assertThat(failure.map(String::length)).isEqualTo(new Failure<Integer>(cause));
        }

        @Test
        void orIfNotFound() {
            assertThat(failure.orIfNotFound(() -> "other")).isEqualTo(new Failure<String>(cause));
        }

        @Test
        void fold() {
            final String folded = failure.fold(value -> value, () -> "missing", failed -> "failed");

            assertThat(folded).isEqualTo("failed");
        }

        @Test
        void orElseThrow() {
            assertThatThrownBy(failure::orElseThrow).isSameAs(cause);
        }

        @Test
        void isFound() {
            assertThat(failure.isFound()).isFalse();
        }

        @Test
        void isNotFound() {
            assertThat(failure.isNotFound()).isFalse();
        }

        @Test
        void isFailure() {
            assertThat(failure.isFailure()).isTrue();
        }
    }
}
