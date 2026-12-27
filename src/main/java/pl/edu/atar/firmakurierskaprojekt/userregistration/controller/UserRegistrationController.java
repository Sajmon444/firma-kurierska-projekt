package pl.edu.atar.firmakurierskaprojekt.userregistration.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.edu.atar.firmakurierskaprojekt.config.WebSessionAuthenticator;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.service.UserRegistrationService;

/**
 * Kontroler obsługujący stronę startową oraz rejestrację nowych użytkowników.
 *
 * @author Szymon Pawełczyk
 */
@Controller
@RequiredArgsConstructor
public class UserRegistrationController {

    private final UserRegistrationService userRegistrationService;
    private final WebSessionAuthenticator webSessionAuthenticator;

    /**
     * Przekierowuje na stronę główną dla zalogowanego użytkownika lub na formularz logowania.
     *
     * @param authentication bieżący obiekt uwierzytelnienia (może być {@code null})
     * @return docelowe przekierowanie HTTP
     */
    @GetMapping("/")
    public String home(Authentication authentication) {
        if (authentication != null && authentication.isAuthenticated()) {
            return "redirect:/home.html";
        }
        return "redirect:/rejestracja/logowanie.html";
    }

    /**
     * Rejestruje nowe konto użytkownika i rozpoczyna dla niego sesję HTTP.
     *
     * @param login              wybrany login
     * @param phone              numer telefonu odbiorcy
     * @param password           hasło użytkownika
     * @param confirmPassword    potwierdzenie hasła
     * @param request            bieżące żądanie HTTP
     * @param response           bieżąca odpowiedź HTTP
     * @param redirectAttributes atrybuty przekierowania na wypadek błędu walidacji
     * @return przekierowanie na stronę główną lub z powrotem na formularz rejestracji
     */
    @PostMapping("/register")
    public String register(
            @RequestParam String login,
            @RequestParam String phone,
            @RequestParam String password,
            @RequestParam String confirmPassword,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User user = userRegistrationService.registerUser(login, phone, password, confirmPassword);
            webSessionAuthenticator.authenticate(user.getLogin(), request, response);
            return "redirect:/home.html";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addAttribute("error", e.getMessage());
            return "redirect:/rejestracja/rejestracja.html";
        }
    }
}
