package pl.edu.atar.firmakurierskaprojekt.userregistration.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class UserRegistrationServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UserRegistrationService userRegistrationService;

    @BeforeEach
    void setUp() {
        userRegistrationService = new UserRegistrationService(userRepository, passwordEncoder);
    }

    @Test
    void shouldRegisterUserWithNormalizedPhoneAndEncodedPassword() {
        when(userRepository.existsByLogin("janek")).thenReturn(false);
        when(userRepository.existsByPhone("500600700")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = userRegistrationService.registerUser("  janek  ", " +48 500-600-700 ", "haslo123", "haslo123");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("janek");
        assertThat(captor.getValue().getPhone()).isEqualTo("500600700");
        assertThat(captor.getValue().getPassword()).isNotEqualTo("haslo123");
        assertThat(passwordEncoder.matches("haslo123", captor.getValue().getPassword())).isTrue();
        assertThat(saved.getLogin()).isEqualTo("janek");
    }

    @Test
    void shouldRejectBlankOrShortLoginInvalidPhoneAndEmptyOrMismatchedPasswords() {
        assertThatThrownBy(() -> userRegistrationService.registerUser("   ", "500600700", "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Login jest wymagany.");

        assertThatThrownBy(() -> userRegistrationService.registerUser("ab", "500600700", "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Login musi mieć co najmniej 3 znaki.");

        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", null, "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Numer telefonu jest wymagany.");

        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", "12345", "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("9 cyfr");

        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", "500600700", "haslo1", "haslo2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Hasła nie są takie same.");

        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", "500600700", "", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Hasło musi mieć co najmniej 6 znaków.");

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void shouldRejectDuplicateLoginPhoneAndConcurrentConstraintViolation() {
        when(userRepository.existsByLogin("janek")).thenReturn(true);
        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", "500600700", "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Użytkownik o takim loginie już istnieje.");

        when(userRepository.existsByLogin("anna")).thenReturn(false);
        when(userRepository.existsByPhone("500600700")).thenReturn(true);
        assertThatThrownBy(() -> userRegistrationService.registerUser("anna", "500600700", "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Użytkownik z takim numerem telefonu już istnieje.");

        when(userRepository.existsByPhone("500600701")).thenReturn(false);
        when(userRepository.saveAndFlush(any(User.class))).thenThrow(new DataIntegrityViolationException("duplicate"));
        assertThatThrownBy(() -> userRegistrationService.registerUser("anna", "500600701", "haslo123", "haslo123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("już istnieje");
    }
}
