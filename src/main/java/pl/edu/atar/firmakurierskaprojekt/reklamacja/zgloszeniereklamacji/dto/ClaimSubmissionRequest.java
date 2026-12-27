package pl.edu.atar.firmakurierskaprojekt.reklamacja.zgloszeniereklamacji.dto;

/**
 * Dane wejściowe do złożenia reklamacji.
 *
 * @param packageId   ID reklamowanej paczki
 * @param description opis problemu i uzasadnienie
 * @author Szymon Pawełczyk
 */
public record ClaimSubmissionRequest(
        Long packageId,
        String description
) {
}
