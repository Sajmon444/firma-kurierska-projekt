package pl.edu.atar.firmakurierskaprojekt.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;

import java.util.Map;

/**
 * Spójnie obsługuje błędy walidacji i stanu dla żądań REST API (/api/**).
 *
 * @author Szymon Pawełczyk
 */
@ControllerAdvice
public class GlobalWebExceptionHandler {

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
