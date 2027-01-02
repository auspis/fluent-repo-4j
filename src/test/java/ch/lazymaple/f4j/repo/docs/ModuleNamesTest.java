package ch.lazymaple.f4j.repo.docs;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import ch.lazymaple.f4j.repo.EnableFluentRepositories;
import ch.lazymaple.f4j.sql.testsupport.annotation.IntegrationTest;

/** The name that a {@code module-info.java} requires. */
@IntegrationTest
class ModuleNamesTest {

    @Test
    void publishedJar_shouldHaveItsModuleName() throws URISyntaxException {
        final Path location = Path.of(EnableFluentRepositories.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
        Assumptions.assumeTrue(Files.isRegularFile(location), "the name is in the jar, built by 'mvn verify'");

        final Set<ModuleReference> moduleReferences = ModuleFinder.of(location).findAll();

        assertThat(moduleReferences)
                .extracting(moduleReference -> moduleReference.descriptor().name())
                .containsExactly("ch.lazymaple.f4j.repo");
    }
}
