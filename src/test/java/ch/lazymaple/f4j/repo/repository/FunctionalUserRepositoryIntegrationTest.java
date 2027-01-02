package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import ch.lazymaple.f4j.repo.functional.Found;
import ch.lazymaple.f4j.repo.functional.NotFound;
import ch.lazymaple.f4j.repo.functional.OptionalResult;
import ch.lazymaple.f4j.repo.functional.Result;
import ch.lazymaple.f4j.repo.functional.Success;
import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.repo.testsupport.example.FunctionalUserCrudRepository;
import ch.lazymaple.f4j.repo.testsupport.example.FunctionalUserRepository;
import ch.lazymaple.f4j.repo.testsupport.example.TestApplication;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/**
 * Integration test for functional repository operations.
 * Verifies the results of the functional repositories on a database.
 */
@IntegrationTest
@SpringBootTest(classes = TestApplication.class)
@ActiveProfiles("test")
class FunctionalUserRepositoryIntegrationTest {

    @Autowired
    private FunctionalUserRepository repository;

    @Autowired
    private FunctionalUserCrudRepository crudRepository;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void setUp() throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            TestDatabaseUtil.H2.truncateUsers(connection);
            TestDatabaseUtil.H2.insertSampleUsers(connection);
        }
    }

    @Test
    void repositoryIsAutomaticallyRegistered() {
        assertThat(repository).isNotNull();
        assertThat(crudRepository).isNotNull();
    }

    @Test
    void crudOnlyRepositorySupportsCoreCrudOperations() {
        User created = new User("Crud User", "crud@test.com").withId(777L);

        Result<User> saveResult = crudRepository.save(created);
        assertThat(saveResult).isInstanceOf(Success.class);
        assertThat(saveResult.orElseThrow().getId()).isEqualTo(777L);

        OptionalResult<User> foundResult = crudRepository.findById(777L);
        assertThat(foundResult).isInstanceOf(Found.class);
        assertThat(foundResult.orElseThrow().getEmail()).isEqualTo("crud@test.com");

        Result<Boolean> deleteResult = crudRepository.deleteById(777L);
        assertThat(deleteResult).isInstanceOf(Success.class);
        assertThat(deleteResult.orElseThrow()).isTrue();

        OptionalResult<User> deletedLookup = crudRepository.findById(777L);
        assertThat(deletedLookup).isInstanceOf(NotFound.class);
    }

    @Nested
    class SaveScenarios {

        @Test
        void saveReturnsSuccess() {
            User user = new User("Functional User", "func@example.com").withId(20L);
            Result<User> result = repository.save(user);

            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow().getName()).isEqualTo("Functional User");
        }

        @Test
        void saveAllReturnsSuccess() {
            List<User> users = List.of(
                    new User("Batch1", "batch1@test.com").withId(30L),
                    new User("Batch2", "batch2@test.com").withId(31L));

            Result<List<User>> result = repository.saveAll(users);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).hasSize(2);
        }
    }

    @Nested
    class FindScenarios {

        @Test
        void findByIdReturnsSuccessWithValue() {
            OptionalResult<User> result = repository.findById(1L);
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).satisfies(user -> {
                assertThat(user.getName()).isEqualTo("John Doe");
            });
        }

        @Test
        void findByIdReturnsNotFound() {
            OptionalResult<User> result = repository.findById(999L);
            assertThat(result).isInstanceOf(NotFound.class);
            assertThat(result.isNotFound()).isTrue();
        }

        @Test
        void findAllReturnsSuccess() {
            Result<List<User>> result = repository.findAll();
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).hasSize(10);
        }

        @Test
        void findAllByIdReturnsSuccess() {
            Result<List<User>> result = repository.findAllById(List.of(1L, 2L, 999L));
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).hasSize(2);
        }

        @Test
        void existsByIdReturnsTrue() {
            Result<Boolean> result = repository.existsById(1L);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isTrue();
        }

        @Test
        void existsByIdReturnsFalse() {
            Result<Boolean> result = repository.existsById(999L);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isFalse();
        }

        @Test
        void countReturnsSuccess() {
            Result<Long> result = repository.count();
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isEqualTo(10L);
        }
    }

    @Nested
    class DeleteScenarios {

        @Test
        void deleteByIdReturnsTrueWhenExists() {
            Result<Boolean> result = repository.deleteById(1L);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isTrue();

            assertThat(repository.findById(1L)).isInstanceOf(NotFound.class);
        }

        @Test
        void deleteByIdReturnsFalseWhenNotFound() {
            Result<Boolean> result = repository.deleteById(999L);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isFalse();
        }

        @Test
        void deleteReturnsSuccess() {
            User user = repository.findById(1L).orElseThrow();
            Result<Boolean> result = repository.delete(user);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isTrue();
        }

        @Test
        void deleteAllByIdReturnsCount() {
            Result<Long> result = repository.deleteAllById(List.of(1L, 2L, 999L));
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isEqualTo(2L);
        }

        @Test
        void deleteAllReturnsCount() {
            Result<Long> result = repository.deleteAll();
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isEqualTo(10L);
        }
    }

    @Nested
    class PagingAndSortingScenarios {

        @Test
        void findAllSortedReturnsSuccess() {
            Result<List<User>> result = repository.findAll(Sort.by("name"));
            assertThat(result).isInstanceOf(Success.class);
            List<User> users = result.orElseThrow();
            assertThat(users).hasSize(10);
            assertThat(users.get(0).getName()).isLessThanOrEqualTo(users.get(1).getName());
        }

        @Test
        void findAllPagedReturnsSuccess() {
            Result<Page<User>> result = repository.findAll(PageRequest.of(0, 3, Sort.by("name")));
            assertThat(result).isInstanceOf(Success.class);
            Page<User> page = result.orElseThrow();
            assertThat(page.getContent()).hasSize(3);
            assertThat(page.getTotalElements()).isEqualTo(10);
            assertThat(page.getTotalPages()).isEqualTo(4);
        }
    }

    @Nested
    class DerivedQueryScenarios {

        @Test
        void findByActivePagedReturnsRequestedPage() {
            final List<Long> active = activeIds();

            final Page<User> page = repository
                    .findByActive(true, PageRequest.of(1, 2, Sort.by("id")))
                    .orElseThrow();

            assertThat(page.getContent()).extracting(User::getId).containsExactlyElementsOf(active.subList(2, 4));
            assertThat(page.getTotalElements()).isEqualTo(active.size());
        }

        @Test
        void findByAgeGreaterThanSlicedReturnsRequestedSlice() {
            final Slice<User> slice = repository
                    .findByAgeGreaterThan(0, PageRequest.of(1, 2, Sort.by("id")))
                    .orElseThrow();

            assertThat(slice.getContent()).hasSize(2);
            assertThat(slice.getNumber()).isEqualTo(1);
        }

        @Test
        void findByNameWithPageableReturnsList() {
            final Result<List<User>> result = repository.findByName("John Doe", PageRequest.of(0, 5));

            assertThat(result.orElseThrow()).extracting(User::getName).containsExactly("John Doe");
        }

        @Test
        void findFirstByActiveWithPageableReturnsFound() {
            final OptionalResult<User> result = repository.findFirstByActive(true, PageRequest.of(0, 1, Sort.by("id")));

            assertThat(result.orElseThrow().getId()).isEqualTo(activeIds().get(0));
        }

        private List<Long> activeIds() {
            return repository.findAll(Sort.by("id")).orElseThrow().stream()
                    .filter(User::getActive)
                    .map(User::getId)
                    .toList();
        }

        @Test
        void findByEmailReturnsSuccess() {
            OptionalResult<User> result = repository.findByEmail("john@example.com");
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow().getName()).isEqualTo("John Doe");
        }

        @Test
        void findByEmailReturnsNotFound() {
            OptionalResult<User> result = repository.findByEmail("nonexistent@example.com");
            assertThat(result).isInstanceOf(NotFound.class);
        }

        @Test
        void findByNameFound() {
            Result<List<User>> result = repository.findByName("John Doe");
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isNotEmpty();
        }

        @Test
        void findByNameNotFound() {
            Result<List<User>> result = repository.findByName("Unknown");
            assertThat(result.orElseThrow()).isEmpty();
        }

        @Test
        void countByActiveReturnsSuccess() {
            Result<Long> result = repository.countByActive(true);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isGreaterThan(0L);
        }

        @Test
        void existsByEmailReturnsSuccess() {
            Result<Boolean> result = repository.existsByEmail("john@example.com");
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isTrue();
        }

        @Test
        void existsByEmailReturnsFalse() {
            Result<Boolean> result = repository.existsByEmail("nobody@example.com");
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isFalse();
        }
    }
}
