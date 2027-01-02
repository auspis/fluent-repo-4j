package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import ch.lazymaple.f4j.repo.connection.FailureHandler;
import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.testsupport.domain.User;

class RepositoryFacadeCoreInjectionTest {

    @Test
    @SuppressWarnings("unchecked")
    void fluentRepository_canBeConstructedWithInjectedCore() {
        CoreRepositoryOperations<User, Long> core = mock(CoreRepositoryOperations.class);
        FluentRepository<User, Long> repository = new FluentRepository<>(core);
        User user = new User("A", "a@test.com").withId(1L);

        when(core.findByIdRaw(1L)).thenReturn(Optional.of(user));

        Optional<User> found = repository.findById(1L);

        assertThat(found).contains(user);
        verify(core).findByIdRaw(1L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void functionalReadRepository_canBeConstructedWithInjectedCore() {
        CoreRepositoryOperations<User, Long> core = mock(CoreRepositoryOperations.class);
        FunctionalReadFluentRepository<User, Long> repository = new FunctionalReadFluentRepository<>(core);
        User user = new User("B", "b@test.com").withId(2L);

        when(core.findByIdRaw(2L)).thenReturn(Optional.of(user));
        when(core.getFailureHandler()).thenReturn(new FailureHandler(mock(FluentConnectionProvider.class)));

        OptionalResult<User> found = repository.findById(2L);

        assertThat(found).isInstanceOf(Found.class);
        assertThat(found.orElseThrow()).isEqualTo(user);
        verify(core).findByIdRaw(2L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void functionalReadWriteRepository_canBeConstructedWithInjectedCore() {
        CoreRepositoryOperations<User, Long> core = mock(CoreRepositoryOperations.class);
        FunctionalReadWriteFluentRepository<User, Long> repository = new FunctionalReadWriteFluentRepository<>(core);
        User user = new User("C", "c@test.com").withId(3L);

        when(core.findByIdRaw(3L)).thenReturn(Optional.of(user));
        when(core.getFailureHandler()).thenReturn(new FailureHandler(mock(FluentConnectionProvider.class)));

        OptionalResult<User> found = repository.findById(3L);

        assertThat(found).isInstanceOf(Found.class);
        assertThat(found.orElseThrow()).isEqualTo(user);
        verify(core).findByIdRaw(3L);
    }
}
