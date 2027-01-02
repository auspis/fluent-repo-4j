package ch.lazymaple.f4j.repo.functional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Transactional;

import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.repo.testsupport.example.FunctionalUserRepository;
import ch.lazymaple.f4j.repo.testsupport.example.TestApplication;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/** A failure inside a {@code @Transactional} method. */
@IntegrationTest
@SpringBootTest(classes = TestApplication.class)
@Import(FailureIntegrationTest.Registrations.class)
@ActiveProfiles("test")
class FailureIntegrationTest {

    @Autowired
    private FunctionalUserRepository repository;

    @Autowired
    private Registration registration;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void setUp() {
        jdbcTemplate.execute((java.sql.Connection connection) -> {
            TestDatabaseUtil.H2.truncateUsers(connection);
            return null;
        });
    }

    @Test
    void rollbackOnFailure() {
        final Result<User> result = registration.saveThenFail();

        assertThat(result.isFailure()).isTrue();
        assertThat(repository.count().orElseThrow()).isZero();
    }

    @Test
    void rollbackOnFailure_notCalledShouldThrowAndRollBack() {
        assertThatThrownBy(registration::saveThenFailWithoutAsking).isInstanceOf(UnexpectedRollbackException.class);

        assertThat(repository.count().orElseThrow()).isZero();
    }

    @TestConfiguration
    static class Registrations {

        @Bean
        Registration registration(FunctionalUserRepository repository) {
            return new Registration(repository);
        }
    }

    static class Registration {

        private final FunctionalUserRepository repository;

        Registration(FunctionalUserRepository repository) {
            this.repository = repository;
        }

        @Transactional
        public Result<User> saveThenFail() {
            return saveThenFailWithoutAsking().rollbackOnFailure();
        }

        @Transactional
        public Result<User> saveThenFailWithoutAsking() {
            return repository
                    .save(new User("Ann", "ann@test.com").withId(1L))
                    .flatMap(saved -> repository.save(new User(null, "nobody@test.com")));
        }
    }
}
