package pl.edu.atar.firmakurierskaprojekt.userlogin.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class UserLoginServiceTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UserLoginService userLoginService;

    @BeforeEach
    void setUp() {
        userLoginService = new UserLoginService(userRepository, passwordEncoder);
    }

    @Test
    void shouldLoginUserWithValidHashedCredentials() {
        User user = User.builder()
                .id(1L)
                .login("test")
                .phone("123456789")
                .password(passwordEncoder.encode("testtest"))
                .build();
        when(userRepository.findByLogin("test")).thenReturn(Optional.of(user));

        User result = userLoginService.loginUser(" test ", "testtest");

        assertThat(result).isSameAs(user);
    }

    @Test
    void shouldThrowWhenCredentialsAreMissingOrInvalid() {
        assertThatThrownBy(() -> userLoginService.loginUser(" ", "testtest"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");

        assertThatThrownBy(() -> userLoginService.loginUser("test", ""))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");

        when(userRepository.findByLogin("unknown")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> userLoginService.loginUser("unknown", "testtest"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");

        User user = User.builder()
                .id(1L)
                .login("test")
                .phone("123456789")
                .password(passwordEncoder.encode("correct123"))
                .build();
        when(userRepository.findByLogin("test")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userLoginService.loginUser("test", "wrong123"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");
    }
}
