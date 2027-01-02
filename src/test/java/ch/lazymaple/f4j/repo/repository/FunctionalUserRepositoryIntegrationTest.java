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
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import ch.lazymaple.f4j.repo.functional.ReadResult;
import ch.lazymaple.f4j.repo.functional.ReadResult.Found;
import ch.lazymaple.f4j.repo.functional.ReadResult.NotFound;
import ch.lazymaple.f4j.repo.functional.WriteResult;
import ch.lazymaple.f4j.repo.functional.WriteResult.Success;
import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.repo.testsupport.example.FunctionalUserCrudRepository;
import ch.lazymaple.f4j.repo.testsupport.example.FunctionalUserRepository;
import ch.lazymaple.f4j.repo.testsupport.example.TestApplication;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/**
 * Integration test for functional repository operations.
 * Verifies split read/write wrappers and explicit found/not-found behavior.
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

        WriteResult<User> saveResult = crudRepository.save(created);
        assertThat(saveResult).isInstanceOf(Success.class);
        assertThat(saveResult.orElseThrow().getId()).isEqualTo(777L);

        ReadResult<User> foundResult = crudRepository.findById(777L);
        assertThat(foundResult).isInstanceOf(Found.class);
        assertThat(foundResult.orElseThrow().getEmail()).isEqualTo("crud@test.com");

        WriteResult<Boolean> deleteResult = crudRepository.deleteById(777L);
        assertThat(deleteResult).isInstanceOf(Success.class);
        assertThat(deleteResult.orElseThrow()).isTrue();

        ReadResult<User> deletedLookup = crudRepository.findById(777L);
        assertThat(deletedLookup).isInstanceOf(NotFound.class);
    }

    @Nested
    class SaveScenarios {

        @Test
        void saveReturnsSuccess() {
            User user = new User("Functional User", "func@example.com").withId(20L);
            WriteResult<User> result = repository.save(user);

            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow().getName()).isEqualTo("Functional User");
        }

        @Test
        void saveAllReturnsSuccess() {
            List<User> users = List.of(
                    new User("Batch1", "batch1@test.com").withId(30L),
                    new User("Batch2", "batch2@test.com").withId(31L));

            WriteResult<List<User>> result = repository.saveAll(users);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).hasSize(2);
        }
    }

    @Nested
    class FindScenarios {

        @Test
        void findByIdReturnsSuccessWithValue() {
            ReadResult<User> result = repository.findById(1L);
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).satisfies(user -> {
                assertThat(user.getName()).isEqualTo("John Doe");
            });
        }

        @Test
        void findByIdReturnsNotFound() {
            ReadResult<User> result = repository.findById(999L);
            assertThat(result).isInstanceOf(NotFound.class);
            assertThat(result.isNotFound()).isTrue();
        }

        @Test
        void findAllReturnsSuccess() {
            ReadResult<List<User>> result = repository.findAll();
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).hasSize(10);
        }

        @Test
        void findAllByIdReturnsSuccess() {
            ReadResult<List<User>> result = repository.findAllById(List.of(1L, 2L, 999L));
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).hasSize(2);
        }

        @Test
        void existsByIdReturnsTrue() {
            ReadResult<Boolean> result = repository.existsById(1L);
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isTrue();
        }

        @Test
        void existsByIdReturnsFalse() {
            ReadResult<Boolean> result = repository.existsById(999L);
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isFalse();
        }

        @Test
        void countReturnsSuccess() {
            ReadResult<Long> result = repository.count();
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isEqualTo(10L);
        }
    }

    @Nested
    class DeleteScenarios {

        @Test
        void deleteByIdReturnsTrueWhenExists() {
            WriteResult<Boolean> result = repository.deleteById(1L);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isTrue();

            assertThat(repository.findById(1L)).isInstanceOf(NotFound.class);
        }

        @Test
        void deleteByIdReturnsFalseWhenNotFound() {
            WriteResult<Boolean> result = repository.deleteById(999L);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isFalse();
        }

        @Test
        void deleteReturnsSuccess() {
            User user = repository.findById(1L).orElseThrow();
            WriteResult<Boolean> result = repository.delete(user);
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isTrue();
        }

        @Test
        void deleteAllByIdReturnsCount() {
            WriteResult<Long> result = repository.deleteAllById(List.of(1L, 2L, 999L));
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isEqualTo(2L);
        }

        @Test
        void deleteAllReturnsCount() {
            WriteResult<Long> result = repository.deleteAll();
            assertThat(result).isInstanceOf(Success.class);
            assertThat(result.orElseThrow()).isEqualTo(10L);
        }
    }

    @Nested
    class PagingAndSortingScenarios {

        @Test
        void findAllSortedReturnsSuccess() {
            ReadResult<List<User>> result = repository.findAll(Sort.by("name"));
            assertThat(result).isInstanceOf(Found.class);
            List<User> users = result.orElseThrow();
            assertThat(users).hasSize(10);
            assertThat(users.get(0).getName()).isLessThanOrEqualTo(users.get(1).getName());
        }

        @Test
        void findAllPagedReturnsSuccess() {
            ReadResult<Page<User>> result = repository.findAll(PageRequest.of(0, 3, Sort.by("name")));
            assertThat(result).isInstanceOf(Found.class);
            Page<User> page = result.orElseThrow();
            assertThat(page.getContent()).hasSize(3);
            assertThat(page.getTotalElements()).isEqualTo(10);
            assertThat(page.getTotalPages()).isEqualTo(4);
        }
    }

    @Nested
    class DerivedQueryScenarios {

        @Test
        void findByEmailReturnsSuccess() {
            ReadResult<User> result = repository.findByEmail("john@example.com");
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow().getName()).isEqualTo("John Doe");
        }

        @Test
        void findByEmailReturnsNotFound() {
            ReadResult<User> result = repository.findByEmail("nonexistent@example.com");
            assertThat(result).isInstanceOf(NotFound.class);
        }

        @Test
        void findByNameFound() {
            ReadResult<List<User>> result = repository.findByName("John Doe");
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isNotEmpty();
        }

        @Test
        void findByNameNotFound() {
            ReadResult<List<User>> result = repository.findByName("Unknown");
            assertThat(result).isInstanceOf(NotFound.class);
        }

        @Test
        void countByActiveReturnsSuccess() {
            ReadResult<Long> result = repository.countByActive(true);
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isGreaterThan(0L);
        }

        @Test
        void existsByEmailReturnsSuccess() {
            ReadResult<Boolean> result = repository.existsByEmail("john@example.com");
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isTrue();
        }

        @Test
        void existsByEmailReturnsFalse() {
            ReadResult<Boolean> result = repository.existsByEmail("nobody@example.com");
            assertThat(result).isInstanceOf(Found.class);
            assertThat(result.orElseThrow()).isFalse();
        }
    }
}
