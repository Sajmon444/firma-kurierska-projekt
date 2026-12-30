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
 * Kontroler REST do rozpoczynania procesu obsługi nieudanego doręczenia ({@code Process_ExceptionHandling})
 * oraz podglądu zgłoszonych wyjątków.
 * Nie jest jeszcze podpięty do reszty aplikacji ani widoków.
 *
 * @author Szymon Pawełczek
 */
@RestController
@RequestMapping("/api/exception-handling/zgloszenia")
@RequiredArgsConstructor
public class ExceptionHandlingStartController {

    private final ExceptionHandlingStartService exceptionHandlingStartService;

    /**
     * Zapisuje zgłoszenie wyjątku i startuje proces {@code Process_ExceptionHandling}.
     *
     * @param request   dane inicjujące obsługę wyjątku
     * @param principal zalogowany użytkownik
     * @return mapa z kluczem instancji procesu w Camundzie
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
     * Zwraca zgłoszenia wyjątków utworzone przez zalogowanego użytkownika.
     *
     * @param principal zalogowany użytkownik
     * @return lista zgłoszeń
     */
    @GetMapping
    public List<ExceptionHandlingSummaryDto> getMyExceptions(Principal principal) {
        return exceptionHandlingStartService.getExceptionsForUser(principal.getName());
    }

    /**
     * Zwraca zgłoszenia wyjątków dla wskazanej paczki.
     *
     * @param packageId identyfikator paczki
     * @return lista zgłoszeń dla paczki
     */
    @GetMapping("/paczka/{packageId}")
    public List<ExceptionHandlingSummaryDto> getExceptionsByPackage(@PathVariable Long packageId) {
        return exceptionHandlingStartService.getExceptionsForPackage(packageId);
    }
}
