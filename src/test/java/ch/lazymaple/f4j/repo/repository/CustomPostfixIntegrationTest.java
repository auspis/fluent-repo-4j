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
import ch.lazymaple.f4j.repo.testsupport.fragment.postfix.PostfixQueriesCustom;
import ch.lazymaple.f4j.repo.testsupport.fragment.postfix.PostfixUserRepository;
import ch.lazymaple.f4j.repo.testsupport.util.DataSourceTestUtil;
import ch.lazymaple.f4j.sql.testsupport.TestDatabaseUtil;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/**
 * Integration test verifying that custom fragments with a non-default
 * {@code repositoryImplementationPostfix} are correctly discovered and
 * receive the Fluent context.
 */
@IntegrationTest
@SpringBootTest(classes = CustomPostfixIntegrationTest.TestConfig.class)
@TestPropertySource(
        properties = {
            "spring.datasource.url=jdbc:h2:mem:custom-postfix-test;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
            "spring.datasource.driver-class-name=org.h2.Driver",
            "spring.datasource.username=sa",
            "spring.datasource.password=",
            "logging.level.ch.lazymaple.f4j.repo=DEBUG"
        })
class CustomPostfixIntegrationTest {

    @Autowired
    private PostfixUserRepository repository;

    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void setUp() throws SQLException {
        DataSourceTestUtil.createUsersTable(dataSource);
        TestDatabaseUtil.H2.insertSampleUsers(dataSource.getConnection());
    }

    @Nested
    class CustomPostfixDiscovery {

        @Test
        void findUsersByEmailReturnsMatch() {
            assertThat(repository.findUsersByEmail("john@example.com"))
                    .hasSize(1)
                    .extracting(User::getName)
                    .containsExactly("John Doe");
        }

        @Test
        void findUsersByEmailNoMatch() {
            assertThat(repository.findUsersByEmail("nobody@example.com")).isEmpty();
        }

        @Test
        void crudMethodsStillWork() {
            assertThat(repository.count()).isEqualTo(10);
            assertThat(repository.findById(1L)).isPresent();
        }
    }

    @Nested
    class ContextInjection {

        @Autowired
        private PostfixQueriesCustom impl;

        @Test
        void fragmentReceivedContext() {
            assertThat(impl.getContext()).isNotNull();
            assertThat(impl.getContext().dsl()).isNotNull();
            assertThat(impl.getContext().connectionProvider()).isNotNull();
        }
    }

    @EnableAutoConfiguration
    @EnableFluentRepositories(
            basePackageClasses = PostfixUserRepository.class,
            repositoryImplementationPostfix = "Custom",
            includeFilters =
                    @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = PostfixUserRepository.class))
    static class TestConfig {}
}
