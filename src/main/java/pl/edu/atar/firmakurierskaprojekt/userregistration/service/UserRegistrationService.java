package pl.edu.atar.firmakurierskaprojekt.userregistration.service;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.Objects;

/**
 * Realizuje logikę biznesową rejestracji użytkownika wraz z walidacją, normalizacją telefonu i hashowaniem hasła.
 *
 * @author Szymon Pawełczyk
 */
@Service
@RequiredArgsConstructor
public class UserRegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public static String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("Numer telefonu jest wymagany.");
        }
        String digits = phone.trim().replaceAll("[\\s\\-()]", "");
        if (digits.startsWith("+48")) {
            digits = digits.substring(3);
        } else if (digits.startsWith("0048")) {
            digits = digits.substring(4);
        }
        if (!digits.matches("\\d{9}")) {
            throw new IllegalArgumentException("Podaj poprawny numer telefonu (dokładnie 9 cyfr).");
        }
        return digits;
    }

    @Transactional
    public User registerUser(String login, String phone, String password, String confirmPassword) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login jest wymagany.");
        }
        String trimmedLogin = login.trim();
        if (trimmedLogin.length() < 3) {
            throw new IllegalArgumentException("Login musi mieć co najmniej 3 znaki.");
        }

        String normalizedPhone = normalizePhone(phone);

        if (password == null || !Objects.equals(password, confirmPassword)) {
            throw new IllegalArgumentException("Hasła nie są takie same.");
        }
        if (password.isBlank() || password.length() < 6) {
            throw new IllegalArgumentException("Hasło musi mieć co najmniej 6 znaków.");
        }

        if (userRepository.existsByLogin(trimmedLogin)) {
            throw new IllegalArgumentException("Użytkownik o takim loginie już istnieje.");
        }
        if (userRepository.existsByPhone(normalizedPhone)) {
            throw new IllegalArgumentException("Użytkownik z takim numerem telefonu już istnieje.");
        }

        User user = User.builder()
                .login(trimmedLogin)
                .phone(normalizedPhone)
                .password(passwordEncoder.encode(password))
                .build();

        try {
            return userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new IllegalArgumentException("Użytkownik o podanym loginie lub numerze telefonu już istnieje.", ex);
        }
    }
}
