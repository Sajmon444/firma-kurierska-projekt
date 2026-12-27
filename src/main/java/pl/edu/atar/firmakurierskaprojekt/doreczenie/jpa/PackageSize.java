package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import java.util.Locale;

/**
 * Ujednolicony gabaryt przesyłki (obsługujący zarówno oznaczenia z formularza HTML, jak i skróty S/M/L).
 *
 * @author Szymon Pawełczyk
 */
public enum PackageSize {
    SMALL,
    MEDIUM,
    LARGE;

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
