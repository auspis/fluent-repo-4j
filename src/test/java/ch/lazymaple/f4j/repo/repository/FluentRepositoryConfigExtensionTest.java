package ch.lazymaple.f4j.repo.repository;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FluentRepositoryConfigExtensionTest {

    private final FluentRepositoryConfigExtension extension = new FluentRepositoryConfigExtension();

    @Test
    void getModuleName() {
        assertThat(extension.getModuleName()).isEqualTo("FluentRepo4j");
    }

    @Test
    void getRepositoryFactoryBeanClassName() {
        assertThat(extension.getRepositoryFactoryBeanClassName())
                .isEqualTo(FluentRepositoryFactoryBean.class.getName());
    }

    @Test
    void getModulePrefix() {
        assertThat(extension.getModulePrefix()).isEqualTo("fluent-repo-4j");
    }
}
