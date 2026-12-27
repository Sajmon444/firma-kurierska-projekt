package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto;

/**
 * Dane wejściowe do uruchomienia procesu obsługi nieudanego doręczenia ({@code Process_ExceptionHandling}).
 *
 * @param packageId  identyfikator paczki (mapowany na zmienną BPMN {@code id_paczki})
 * @param reasonCode opcjonalny kod przyczyny niepowodzenia (mapowany na zmienną BPMN {@code kod_przyczyny})
 * @author Szymon Pawełczek
 */
public record ExceptionHandlingStartRequest(
        Long packageId,
        String reasonCode
) {
}
