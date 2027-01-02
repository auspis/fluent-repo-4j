package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import ch.lazymaple.f4j.repo.FluentPersistable;
import ch.lazymaple.f4j.repo.connection.FailureHandler;
import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.repo.functional.Failure;
import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.NotFound;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.functional.Success;
import ch.lazymaple.f4j.repo.testsupport.domain.User;

@SuppressWarnings("unchecked")
class FunctionalFluentRepositoryTest {

    private CoreRepositoryOperations<User, Long> core;
    private SaveDecisionResolver<User, Long> resolver;
    private FunctionalReadFluentRepository<User, Long> readRepository;
    private FunctionalWriteFluentRepository<User, Long> writeRepository;

    @BeforeEach
    void setUp() {
        core = mock(CoreRepositoryOperations.class);
        resolver = mock(SaveDecisionResolver.class);
        when(core.getSaveDecisionResolver()).thenReturn(resolver);
        when(core.getFailureHandler()).thenReturn(new FailureHandler(mock(FluentConnectionProvider.class)));
        readRepository = new FunctionalReadFluentRepository<>(core);
        writeRepository = new FunctionalWriteFluentRepository<>(core);
    }

    @Nested
    class WriteBranches {

        @Test
        void save_insertAutoId() {
            User user = new User("Alice", "alice@test.com");
            when(resolver.apply(user)).thenReturn(SaveAction.INSERT_AUTO_ID);
            when(core.insertWithIdentity(user)).thenReturn(user);

            Result<User> result = writeRepository.save(user);

            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isSameAs(user);
            verify(core).insertWithIdentity(user);
        }

        @Test
        void save_errorReturnsFailure() {
            User user = new User("Alice", "alice@test.com").withId(99L);
            when(resolver.apply(user)).thenReturn(SaveAction.ERROR);

            Result<User> result = writeRepository.save(user);

            assertThat(result.isFailure()).isTrue();
        }

        @Test
        void save_optimisticLockingFailureReturnsFailure() {
            User user = new User("Alice", "alice@test.com").withId(1L);
            when(resolver.apply(user)).thenReturn(SaveAction.UPDATE);
            when(core.update(user)).thenThrow(new OptimisticLockingFailureException("Entity not found for update"));

            Result<User> result = writeRepository.save(user);

            assertThat(result.isFailure()).isTrue();
        }

        @Test
        void save_fluentPersistableMarkedPersisted() {
            FluentPersistable<Integer> entity = mock(FluentPersistable.class);

            CoreRepositoryOperations<FluentPersistable<Integer>, Integer> fpCore = mock(CoreRepositoryOperations.class);
            SaveDecisionResolver<FluentPersistable<Integer>, Integer> fpResolver = mock(SaveDecisionResolver.class);
            when(fpCore.getSaveDecisionResolver()).thenReturn(fpResolver);
            when(fpCore.getFailureHandler()).thenReturn(new FailureHandler(mock(FluentConnectionProvider.class)));
            when(fpResolver.apply(entity)).thenReturn(SaveAction.INSERT_PROVIDED_ID);
            when(fpCore.insertWithProvidedId(entity)).thenReturn(entity);

            FunctionalWriteFluentRepository<FluentPersistable<Integer>, Integer> fpRepo =
                    new FunctionalWriteFluentRepository<>(fpCore);

            Result<FluentPersistable<Integer>> result = fpRepo.save(entity);

            assertThat(result.isSuccess()).isTrue();
            verify(entity).markPersisted();
        }

        @Test
        void deleteAllEntities_countsDeleted() {
            User u1 = new User("A", "a@test.com").withId(1L);
            User u2 = new User("B", "b@test.com").withId(2L);
            when(core.getEntityId(u1)).thenReturn(1L);
            when(core.getEntityId(u2)).thenReturn(2L);
            when(core.deleteByIdRaw(1L)).thenReturn(1);
            when(core.deleteByIdRaw(2L)).thenReturn(0);

            Result<Long> result = writeRepository.deleteAll(List.of(u1, u2));

            assertThat(result.isSuccess()).isTrue();
            assertThat(result.orElseThrow()).isEqualTo(1L);
        }

        @Test
        void save_shouldReturnFailureOnDatabaseError() {
            final User user = new User("Alice", "alice@test.com").withId(1L);
            when(resolver.apply(user)).thenReturn(SaveAction.INSERT_PROVIDED_ID);
            when(core.insertWithProvidedId(user)).thenThrow(new DuplicateKeyException("email"));

            final Result<User> result = writeRepository.save(user);

            assertThat(result).isInstanceOf(Failure.class);
        }

        @Test
        void saveAll_shouldStopAtFirstFailure() {
            final User first = new User("A", "a@test.com").withId(1L);
            final User second = new User("B", "b@test.com").withId(2L);
            when(resolver.apply(first)).thenReturn(SaveAction.ERROR);

            final Result<List<User>> result = writeRepository.saveAll(List.of(first, second));

            assertThat(result).isInstanceOf(Failure.class);
            verify(resolver, never()).apply(second);
        }

        @Test
        void delete_shouldReturnFailureForNullId() {
            final Result<Boolean> result = writeRepository.delete(new User("A", "a@test.com"));

            assertThat(result.isFailure()).isTrue();
        }

        @Test
        void deleteById_shouldReturnFailureOnDatabaseError() {
            when(core.deleteByIdRaw(1L)).thenThrow(new TransientDataAccessResourceException("db down"));

            assertThat(writeRepository.deleteById(1L).isFailure()).isTrue();
        }

        @Test
        void deleteAllById_shouldReturnFailureOnDatabaseError() {
            when(core.deleteByIdRaw(1L)).thenThrow(new TransientDataAccessResourceException("db down"));

            assertThat(writeRepository.deleteAllById(List.of(1L)).isFailure()).isTrue();
        }

        @Test
        void deleteAllEntities_shouldReturnFailureForEntityWithNullId() {
            final Result<Long> result = writeRepository.deleteAll(List.of(new User("A", "a@test.com")));

            assertThat(result.isFailure()).isTrue();
        }

        @Test
        void deleteAll_shouldReturnFailureOnDatabaseError() {
            when(core.deleteAllRaw()).thenThrow(new TransientDataAccessResourceException("db down"));

            assertThat(writeRepository.deleteAll().isFailure()).isTrue();
        }
    }

    @Nested
    class ReadBranches {

        @Test
        void findById_returnsFound() {
            User user = new User("Read", "read@test.com").withId(1L);
            when(core.findByIdRaw(1L)).thenReturn(Optional.of(user));

            OptionalResult<User> result = readRepository.findById(1L);

            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isEqualTo(user);
        }

        @Test
        void findById_returnsNotFound() {
            when(core.findByIdRaw(999L)).thenReturn(Optional.empty());

            OptionalResult<User> result = readRepository.findById(999L);

            assertThat(result).isInstanceOf(NotFound.class);
        }

        @Test
        void findAllPaged_shouldReturnEmptyPageWhenOffsetExceedsTotal() {
            when(core.countRaw()).thenReturn(5L);

            final Result<Page<User>> result = readRepository.findAll(PageRequest.of(10, 3));

            assertThat(result.orElseThrow().getContent()).isEmpty();
            assertThat(result.orElseThrow().getTotalElements()).isEqualTo(5);
            verify(core, never()).findAllRaw(any(Sort.class), any());
        }

        @Test
        void findAllPaged_shouldReturnEmptyPageWhenTotalIsZero() {
            when(core.countRaw()).thenReturn(0L);

            final Result<Page<User>> result = readRepository.findAll(PageRequest.of(0, 10));

            assertThat(result.orElseThrow()).isEmpty();
            verify(core, never()).findAllRaw(any(Sort.class), any());
        }

        @Test
        void findAllPaged_shouldReturnAllRowsForUnpaged() {
            final User user = new User("Read", "read@test.com").withId(1L);
            when(core.findAllRaw(Sort.unsorted(), null)).thenReturn(List.of(user));

            final Result<Page<User>> result = readRepository.findAll(Pageable.unpaged());

            assertThat(result.orElseThrow().getContent()).containsExactly(user);
        }

        @Test
        void findAll_shouldReturnFailureOnDatabaseError() {
            when(core.findAllRaw(Sort.unsorted(), null)).thenThrow(new TransientDataAccessResourceException("db down"));

            final Result<List<User>> result = readRepository.findAll();

            assertThat(result).isInstanceOf(Failure.class);
        }

        @Test
        void findAll_shouldReturnEmptyList() {
            when(core.findAllRaw(Sort.unsorted(), null)).thenReturn(List.of());

            final Result<List<User>> result = readRepository.findAll();

            assertThat(result).isEqualTo(new Success<>(List.of()));
        }

        @Test
        void findAllById_shouldReturnEmptyListWhenNoneMatch() {
            when(core.findByIdRaw(1L)).thenReturn(Optional.empty());

            final Result<List<User>> result = readRepository.findAllById(List.of(1L));

            assertThat(result).isEqualTo(new Success<>(List.of()));
        }
    }
}
