package pl.edu.atar.firmakurierskaprojekt.userlogin.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@Tag("common")
@ExtendWith(MockitoExtension.class)
class UserLoginServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private UserLoginService userLoginService;

    @Test
    void shouldLoginUserWithValidCredentials() {
        User user = User.builder().id(1L).login("test").phone("123456789").password("testtest").build();
        when(userRepository.findByLogin("test")).thenReturn(Optional.of(user));

        User result = userLoginService.loginUser(" test ", "testtest");

        assertThat(result).isSameAs(user);
    }

    @Test
    void shouldThrowWhenLoginOrPasswordIsMissing() {
        assertThatThrownBy(() -> userLoginService.loginUser(" ", "testtest"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");

        assertThatThrownBy(() -> userLoginService.loginUser("test", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");
    }

    @Test
    void shouldThrowWhenUserNotFound() {
        when(userRepository.findByLogin("unknown")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userLoginService.loginUser("unknown", "pass"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");
    }

    @Test
    void shouldThrowWhenPasswordDoesNotMatch() {
        User user = User.builder().id(1L).login("test").phone("123456789").password("correct").build();
        when(userRepository.findByLogin("test")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> userLoginService.loginUser("test", "wrong"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Nieprawidłowy login lub hasło.");
    }
}
