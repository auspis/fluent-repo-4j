package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.TestPropertySource;

import ch.lazymaple.f4j.repo.EnableFluentRepositories;
import ch.lazymaple.f4j.repo.testsupport.domain.User;
import ch.lazymaple.f4j.repo.testsupport.fragment.nonaware.PlainUserRepository;
import ch.lazymaple.f4j.repo.testsupport.util.DataSourceTestUtil;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/**
 * Integration test verifying that custom fragments NOT implementing
 * {@link ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware}
 * continue to work correctly — the context injection is opt-in.
 */
@IntegrationTest
@SpringBootTest(classes = NonAwareFragmentIntegrationTest.TestConfig.class)
@TestPropertySource(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:non-aware-test;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "logging.level.ch.lazymaple.f4j.repo=DEBUG"
        })
class NonAwareFragmentIntegrationTest {

    @Autowired
    private PlainUserRepository repository;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void setUp() throws SQLException {
        DataSourceTestUtil.createUsersTable(dataSource);
        TestDatabaseUtil.H2.insertSampleUsers(dataSource.getConnection());
    }

    @Nested
    class NonAwareFragmentWorks {

        @Test
        void customMethodReturnsExpectedValue() {
            assertThat(repository.greetUser("Alice")).isEqualTo("Hello, Alice");
        }

        @Test
        void crudMethodsStillWork() {
            assertThat(repository.count()).isEqualTo(10);
            assertThat(repository.findById(1L)).isPresent();
        }

        @Test
        void saveAndCustomMethodCoexist() {
            repository.save(new User("Bob Builder", "bob-builder@example.com").withId(100));

            assertThat(repository.count()).isEqualTo(11);
            assertThat(repository.greetUser("Bob")).isEqualTo("Hello, Bob");
        }
    }

    @EnableAutoConfiguration
    @EnableFluentRepositories(
            basePackageClasses = PlainUserRepository.class,
            includeFilters =
                    @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = PlainUserRepository.class))
    static class TestConfig {}
}
