package pl.edu.atar.firmakurierskaprojekt.userregistration.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class UserRegistrationServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserRegistrationService userRegistrationService;

    @Test
    void shouldRegisterUserWithTrimmedFields() {
        when(userRepository.existsByLogin("janek")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User saved = userRegistrationService.registerUser("  janek  ", " 500600700 ", "haslo123", "haslo123");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getLogin()).isEqualTo("janek");
        assertThat(captor.getValue().getPhone()).isEqualTo("500600700");
        assertThat(captor.getValue().getPassword()).isEqualTo("haslo123");
        assertThat(saved.getLogin()).isEqualTo("janek");
    }

    @Test
    void shouldThrowWhenLoginIsBlank() {
        assertThatThrownBy(() -> userRegistrationService.registerUser("   ", "500600700", "pass", "pass"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Login jest wymagany.");

        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenPhoneIsBlank() {
        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", null, "pass", "pass"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Numer telefonu jest wymagany.");

        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenPasswordsDoNotMatch() {
        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", "500600700", "pass1", "pass2"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Hasła nie są takie same.");

        verify(userRepository, never()).save(any());
    }

    @Test
    void shouldThrowWhenLoginAlreadyExists() {
        when(userRepository.existsByLogin("janek")).thenReturn(true);

        assertThatThrownBy(() -> userRegistrationService.registerUser("janek", "500600700", "pass", "pass"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Użytkownik o takim loginie już istnieje.");

        verify(userRepository, never()).save(any());
    }
}
