package pl.edu.atar.firmakurierskaprojekt.userlogin.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import pl.edu.atar.firmakurierskaprojekt.config.WebSessionAuthenticator;
import pl.edu.atar.firmakurierskaprojekt.userlogin.service.UserLoginService;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;

/**
 * Kontroler obsługujący logowanie użytkownika na podstawie formularza HTTP.
 *
 * @author Szymon Pawełczyk
 */
@Controller
@RequiredArgsConstructor
public class UserLoginController {

    private final UserLoginService userLoginService;
    private final WebSessionAuthenticator webSessionAuthenticator;

    /**
     * Weryfikuje dane logowania i zapisuje sesję użytkownika.
     *
     * @param login              login użytkownika
     * @param password           hasło użytkownika
     * @param request            bieżące żądanie HTTP
     * @param response           bieżąca odpowiedź HTTP
     * @param redirectAttributes atrybuty przekierowania na wypadek błędu
     * @return przekierowanie na stronę główną lub z powrotem na formularz logowania
     */
    @PostMapping("/login")
    public String login(
            @RequestParam String login,
            @RequestParam String password,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes
    ) {
        try {
            User user = userLoginService.loginUser(login, password);
            webSessionAuthenticator.authenticate(user.getLogin(), request, response);
            return "redirect:/home.html";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addAttribute("error", e.getMessage());
            return "redirect:/rejestracja/logowanie.html";
        }
    }
}
