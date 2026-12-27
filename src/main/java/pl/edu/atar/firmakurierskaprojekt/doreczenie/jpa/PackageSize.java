package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import java.util.Locale;

/**
 * Gabaryt przesyłki (akceptuje pełne nazwy z formularza oraz skróty {@code S}, {@code M}, {@code L}).
 *
 * @author Szymon Pawełczyk
 */
public enum PackageSize {
    SMALL,
    MEDIUM,
    LARGE;

    /**
     * Parsuje wartość tekstową na stałą {@link PackageSize}.
     *
     * @param raw oznaczenie gabarytu
     * @return dopasowany gabaryt paczki
     * @throws IllegalArgumentException gdy wartość jest pusta lub nieobsługiwana
     */
    public static PackageSize fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Gabaryt paczki jest wymagany.");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "SMALL", "S" -> SMALL;
            case "MEDIUM", "M" -> MEDIUM;
            case "LARGE", "L" -> LARGE;
            default -> throw new IllegalArgumentException("Nieobsługiwany gabaryt paczki: " + raw);
        };
    }
}
