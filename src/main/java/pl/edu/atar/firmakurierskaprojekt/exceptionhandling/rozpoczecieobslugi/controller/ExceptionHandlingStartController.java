package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingStartRequest;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto.ExceptionHandlingSummaryDto;
import pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.service.ExceptionHandlingStartService;

import java.security.Principal;
import java.util.List;
import java.util.Map;

/**
 * Kontroler REST obsługujący inicjowanie procesu obsługi nieudanego doręczenia
 * ({@code Process_ExceptionHandling}), potwierdzanie odbioru przesyłki przekierowanej do punktu PUDO
 * oraz odczyt zgłoszonych wyjątków pod ścieżką {@code /api/exception-handling/zgloszenia}.
 *
 * @author Szymon Pawełczek
 */
@RestController
@RequestMapping("/api/exception-handling/zgloszenia")
@RequiredArgsConstructor
public class ExceptionHandlingStartController {

    private final ExceptionHandlingStartService exceptionHandlingStartService;

    /**
     * Rejestruje zgłoszenie wyjątku doręczenia i uruchamia proces {@code Process_ExceptionHandling}.
     *
     * @param request   dane inicjujące obsługę wyjątku
     * @param principal aktualnie uwierzytelniony użytkownik
     * @return mapa zawierająca klucz uruchomionej instancji procesu ({@code processInstanceKey})
     */
    @PostMapping
    public Map<String, Object> startExceptionHandling(
            @RequestBody ExceptionHandlingStartRequest request,
            Principal principal
    ) {
        long processInstanceKey = exceptionHandlingStartService.startExceptionHandling(principal.getName(), request);
        return Map.of("processInstanceKey", processInstanceKey);
    }

    /**
     * Zwraca zgłoszenia wyjątków utworzone przez aktualnie zalogowanego użytkownika.
     *
     * @param principal aktualnie uwierzytelniony użytkownik
     * @return lista obiektów {@link ExceptionHandlingSummaryDto} posortowana od najnowszych
     */
    @GetMapping
    public List<ExceptionHandlingSummaryDto> getMyExceptions(Principal principal) {
        return exceptionHandlingStartService.getExceptionsForUser(principal.getName());
    }

    /**
     * Zwraca zgłoszenia wyjątków powiązane ze wskazaną przesyłką po zweryfikowaniu uprawnień użytkownika.
     *
     * @param packageId identyfikator przesyłki
     * @param principal aktualnie uwierzytelniony użytkownik
     * @return lista zgłoszeń wyjątków dla paczki
     */
    @GetMapping("/paczka/{packageId}")
    public List<ExceptionHandlingSummaryDto> getExceptionsByPackage(
            @PathVariable Long packageId,
            Principal principal
    ) {
        return exceptionHandlingStartService.getExceptionsForPackage(packageId, principal.getName());
    }

    /**
     * Potwierdza odbiór przesyłki przekierowanej do punktu PUDO po weryfikacji kodu PIN
     * i publikuje wiadomość {@code Message_Odebrano} do aktywnej instancji procesu.
     *
     * @param packageId identyfikator odbieranej przesyłki
     * @param payload   mapa żądania zawierająca klucz {@code pickupCode}
     * @param principal aktualnie uwierzytelniony użytkownik
     * @return mapa potwierdzająca przyjęcie odbioru
     */
    @PostMapping("/paczka/{packageId}/odbior-w-punkcie")
    public Map<String, Object> confirmPudoPickup(
            @PathVariable Long packageId,
            @RequestBody(required = false) Map<String, String> payload,
            Principal principal
    ) {
        String pickupCode = payload != null ? payload.get("pickupCode") : null;
        exceptionHandlingStartService.confirmPudoPickup(packageId, pickupCode, principal.getName());
        return Map.of("confirmed", true);
    }
}
