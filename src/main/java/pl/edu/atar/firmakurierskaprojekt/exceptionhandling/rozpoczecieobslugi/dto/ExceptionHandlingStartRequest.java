package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.rozpoczecieobslugi.dto;

/**
 * Obiekt żądania REST inicjującego podproces obsługi nieudanego doręczenia ({@code Process_ExceptionHandling}).
 *
 * @param packageId  identyfikator paczki mapowany na zmienną procesu {@code id_paczki}
 * @param reasonCode opcjonalny kod przyczyny niepowodzenia mapowany na zmienną {@code kod_przyczyny}
 * @author Szymon Pawełczek
 */
public record ExceptionHandlingStartRequest(
        Long packageId,
        String reasonCode
) {
}
