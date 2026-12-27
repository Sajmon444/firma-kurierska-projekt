package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto;

import java.util.List;

/**
 * Odpowiedź API z listami paczek zalogowanego użytkownika.
 *
 * @author Szymon Pawełczyk
 */
public record UserPackagesResponse(
        String login,
        List<PackageSummaryDto> sent,
        List<PackageSummaryDto> expected
) {
}
