package pl.edu.atar.firmakurierskaprojekt.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Zapisuje uwierzytelnionego użytkownika w sesji HTTP Spring Security.
 *
 * @author Szymon Pawełczyk
 */
@Component
@RequiredArgsConstructor
public class WebSessionAuthenticator {

    private final SecurityContextRepository securityContextRepository;

    /**
     * Tworzy kontekst bezpieczeństwa z rolą {@code ROLE_USER} dla podanego loginu i zapisuje go w sesji HTTP.
     *
     * @param login    login uwierzytelnionego użytkownika
     * @param request  bieżące żądanie HTTP
     * @param response bieżąca odpowiedź HTTP
     */
    public void authenticate(String login, HttpServletRequest request, HttpServletResponse response) {
        UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken.authenticated(
                login,
                null,
                AuthorityUtils.createAuthorityList("ROLE_USER")
        );
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, request, response);
    }
}
