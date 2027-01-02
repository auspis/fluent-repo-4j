package ch.lazymaple.f4j.repo.mapping;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import ch.lazymaple.f4j.repo.testsupport.domain.User;

class FluentEntityWriterTest {

    @Test
    void getAllColumnValues_shouldRejectAFieldThatCannotBeRead() {
        final FluentEntityInformation<User, Long> userInformation = new FluentEntityInformation<>(User.class);
        userInformation.getColumnToFieldMap().values().forEach(field -> field.setAccessible(false));
        final FluentEntityWriter<User> writer = new FluentEntityWriter<>(userInformation);
        final User user = new User("Alice", "alice@example.com");

        assertThatThrownBy(() -> writer.getAllColumnValues(user))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Cannot read field")
                .hasCauseInstanceOf(IllegalAccessException.class);
    }
}
