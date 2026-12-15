package com.example.ClientPulse.user;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class UserRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Test
    void savesAndReloadsUser() {
        User saved = userRepository.saveAndFlush(
                new User("Alice@Example.com", "$2a$10$notARealHashButLongEnoughToStore", Role.USER));

        Optional<User> reloaded = userRepository.findById(saved.getId());

        assertThat(reloaded).isPresent();
        User user = reloaded.get();
        assertThat(user.getId()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("alice@example.com");
        assertThat(user.getPasswordHash()).isEqualTo("$2a$10$notARealHashButLongEnoughToStore");
        assertThat(user.getRole()).isEqualTo(Role.USER);
        assertThat(user.getCreatedAt()).isNotNull();
    }

    @Test
    void findsUserByEmailIgnoringCase() {
        userRepository.saveAndFlush(new User("bob@example.com", "hash", Role.USER));

        assertThat(userRepository.findByEmailIgnoreCase("BOB@EXAMPLE.COM"))
                .isPresent()
                .get()
                .extracting(User::getEmail)
                .isEqualTo("bob@example.com");
    }

    @Test
    void reportsExistingEmailIgnoringCase() {
        userRepository.saveAndFlush(new User("carol@example.com", "hash", Role.USER));

        assertThat(userRepository.existsByEmailIgnoreCase("CAROL@example.com")).isTrue();
        assertThat(userRepository.existsByEmailIgnoreCase("nobody@example.com")).isFalse();
    }

    @Test
    void duplicateEmailViolatesUniqueConstraint() {
        userRepository.saveAndFlush(new User("duplicate@example.com", "hash", Role.USER));

        assertThatThrownBy(() -> userRepository.saveAndFlush(
                new User("DUPLICATE@example.com", "other-hash", Role.ADMIN)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
