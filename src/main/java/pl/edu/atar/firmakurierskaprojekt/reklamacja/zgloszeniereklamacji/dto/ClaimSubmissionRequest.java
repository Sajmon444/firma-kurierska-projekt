package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto;

/**
 * Obiekt żądania REST zawierający dane wymagane do złożenia reklamacji przesyłki.
 *
 * @param packageId   identyfikator reklamowanej paczki
 * @param description opis problemu i uzasadnienie roszczenia
 * @author Szymon Pawełczyk
 */
public record ClaimSubmissionRequest(
        Long packageId,
        String description
) {
}
