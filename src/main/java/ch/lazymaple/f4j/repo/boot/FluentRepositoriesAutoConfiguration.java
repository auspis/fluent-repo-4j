package ch.lazymaple.f4j.repo.boot;

import javax.sql.DataSource;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnSingleCandidate;
import org.springframework.context.annotation.Bean;

import ch.lazymaple.f4j.repo.EnableFluentRepositories;
import ch.lazymaple.f4j.repo.connection.FluentConnectionProvider;
import ch.lazymaple.f4j.sql.dsl.DSL;
import ch.lazymaple.f4j.sql.dsl.DSLRegistry;

/**
 * Spring Boot {@link AutoConfiguration} for Fluent SQL repositories.
 * <p>
 * Automatically configures:
 * <ul>
 *   <li>{@link FluentConnectionProvider} from the available {@link DataSource}</li>
 *   <li>{@link DSL} via dialect auto-detection from the {@link DataSource}</li>
 * </ul>
 * <p>
 * Activates when the {@link DataSource} class is available on the classpath.
 */
@AutoConfiguration(
        afterName = {
            "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration",
            "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"
        })
@ConditionalOnClass(DataSource.class)
@EnableFluentRepositories
public class FluentRepositoriesAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnSingleCandidate(DataSource.class)
    public FluentConnectionProvider fluentConnectionProvider(DataSource dataSource) {
        return new FluentConnectionProvider(dataSource);
    }

    @Bean
    @ConditionalOnMissingBean
    public DSLRegistry fluentDslRegistry() {
        return DSLRegistry.createWithServiceLoader();
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnSingleCandidate(DataSource.class)
    public DSL fluentDsl(DataSource dataSource, DSLRegistry registry) {
        return DialectDetector.detect(dataSource, registry);
    }
}
