package pl.edu.atar.firmakurierskaprojekt.userlogin.service;

import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

/**
 * Serwis uwierzytelniający użytkownika na podstawie loginu i hasła.
 *
 * @author Szymon Pawełczyk
 */
@Service
@RequiredArgsConstructor
public class UserLoginService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Sprawdza poprawność danych logowania i zwraca encję użytkownika.
     *
     * @param login    login użytkownika
     * @param password hasło w postaci jawnej
     * @return dopasowana encja {@link User}
     * @throws IllegalArgumentException gdy login lub hasło są puste albo niepoprawne
     */
    @Transactional(readOnly = true)
    public User loginUser(String login, String password) {
        if (login == null || login.isBlank() || password == null || password.isBlank()) {
            throw new IllegalArgumentException("Nieprawidłowy login lub hasło.");
        }

        User user = userRepository.findByLogin(login.trim())
                .orElseThrow(() -> new IllegalArgumentException("Nieprawidłowy login lub hasło."));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new IllegalArgumentException("Nieprawidłowy login lub hasło.");
        }

        return user;
    }
}
