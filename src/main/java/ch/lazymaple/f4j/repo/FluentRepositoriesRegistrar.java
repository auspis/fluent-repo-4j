package ch.lazymaple.f4j.repo;

import java.lang.annotation.Annotation;

import org.springframework.data.repository.config.RepositoryBeanDefinitionRegistrarSupport;
import org.springframework.data.repository.config.RepositoryConfigurationExtension;

import ch.lazymaple.f4j.repo.repository.FluentRepositoryConfigExtension;

/**
 * {@link org.springframework.context.annotation.ImportBeanDefinitionRegistrar} to enable
 * {@link EnableFluentRepositories} annotation.
 */
class FluentRepositoriesRegistrar extends RepositoryBeanDefinitionRegistrarSupport {

    @Override
    protected Class<? extends Annotation> getAnnotation() {
        return EnableFluentRepositories.class;
    }

    @Override
    protected RepositoryConfigurationExtension getExtension() {
        return new FluentRepositoryConfigExtension();
    }
}
