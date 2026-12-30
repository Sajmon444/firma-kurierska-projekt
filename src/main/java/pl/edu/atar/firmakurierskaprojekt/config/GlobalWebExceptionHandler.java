package pl.edu.atar.firmakurierskaprojekt.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.Map;

/**
 * Obsługuje wyjątki walidacji i stanu dla żądań REST API ({@code /api/**}).
 *
 * @author Szymon Pawełczyk
 */
@ControllerAdvice
public class GlobalWebExceptionHandler {

    /**
     * Zwraca odpowiedź HTTP 400 dla błędów {@link IllegalArgumentException} zgłoszonych w ramach API.
     * Dla pozostałych ścieżek przekazuje wyjątek dalej.
     *
     * @param ex      wyjątek niepoprawnego argumentu
     * @param request bieżące żądanie HTTP
     * @return odpowiedź z komunikatem błędu w polu {@code error}
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleIllegalArgument(
            IllegalArgumentException ex,
            HttpServletRequest request
    ) {
        if (!request.getRequestURI().startsWith("/api/")) {
            throw ex;
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("error", ex.getMessage()));
    }

    /**
     * Zwraca odpowiedź HTTP 409 dla błędów {@link IllegalStateException} zgłoszonych w ramach API.
     * Dla pozostałych ścieżek przekazuje wyjątek dalej.
     *
     * @param ex      wyjątek niepoprawnego stanu
     * @param request bieżące żądanie HTTP
     * @return odpowiedź z komunikatem błędu w polu {@code error}
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> handleIllegalState(
            IllegalStateException ex,
            HttpServletRequest request
    ) {
        if (!request.getRequestURI().startsWith("/api/")) {
            throw ex;
        }
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of("error", ex.getMessage()));
    }
}
