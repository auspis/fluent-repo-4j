package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;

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
import ch.lazymaple.f4j.repo.testsupport.fragment.mixed.MixedAwareQueriesImpl;
import ch.lazymaple.f4j.repo.testsupport.fragment.mixed.MixedUserRepository;
import ch.lazymaple.f4j.repo.testsupport.util.DataSourceTestUtil;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/**
 * Edge-case integration test: a single repository with both an
 * {@link ch.lazymaple.f4j.repo.fragment.FluentRepositoryContextAware}
 * fragment and a non-aware fragment. Proves they coexist without interference.
 */
@IntegrationTest
@SpringBootTest(classes = MixedFragmentIntegrationTest.TestConfig.class)
@TestPropertySource(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:mixed-fragment-test;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "logging.level.ch.lazymaple.f4j.repo=DEBUG"
        })
class MixedFragmentIntegrationTest {

    @Autowired
    private MixedUserRepository repository;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void setUp() throws SQLException {
        DataSourceTestUtil.createUsersTable(dataSource);
        TestDatabaseUtil.H2.insertSampleUsers(dataSource.getConnection());
    }

    @Nested
    class BothFragmentTypesCoexist {

        @Test
        void awareFragmentMethodWorks() {
            assertThat(repository.findUsersByNameContaining("Doe")).hasSize(1);
        }

        @Test
        void nonAwareFragmentMethodWorks() {
            assertThat(repository.greetUser("John")).isEqualTo("Hello, John");
        }

        @Test
        void crudMethodsStillWork() {
            assertThat(repository.count()).isEqualTo(10);
        }

        @Test
        void allThreeMethodTypesInSequence() {
            repository.save(new User("Alice Smith", "alice-smith@example.com").withId(100));
            assertThat(repository.count()).isEqualTo(11);

            List<User> result = repository.findUsersByNameContaining("Alice");
            assertThat(result).hasSize(2).extracting(User::getName).containsExactlyInAnyOrder("Alice Smith", "Alice");
        }
    }

    @Nested
    class AwareFragmentReceivesContext {

        @Autowired
        private MixedAwareQueriesImpl customQueriesImpl;

        @Test
        void injectedContextIsNotNull() {
            assertThat(customQueriesImpl.getContext()).isNotNull();
            assertThat(customQueriesImpl.getContext().dsl()).isNotNull();
            assertThat(customQueriesImpl.getContext().connectionProvider()).isNotNull();
        }
    }

    @EnableAutoConfiguration
    @EnableFluentRepositories(
            basePackageClasses = MixedUserRepository.class,
            includeFilters =
                    @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = MixedUserRepository.class))
    static class TestConfig {}
}
