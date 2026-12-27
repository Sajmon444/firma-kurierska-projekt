package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto;

import java.util.List;

/**
 * Odpowiedź API z listami paczek zalogowanego użytkownika.
 *
 * @param login    login użytkownika
 * @param sent     przesyłki nadane przez użytkownika
 * @param expected przesyłki oczekiwane przez użytkownika
 * @author Szymon Pawełczyk
 */
public record UserPackagesResponse(
        String login,
        List<PackageSummaryDto> sent,
        List<PackageSummaryDto> expected
) {
}
