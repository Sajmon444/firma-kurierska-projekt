package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import java.util.Locale;

/**
 * Sposób doręczenia przesyłki wraz z jednoznacznym mapowaniem na wariant procesu BPMN.
 *
 * @author Szymon Pawełczyk
 */
public enum DeliveryType {
    HOME("DOM"),
    LOCKER("SKRYTKA");

    private final String bpmnVariant;

    DeliveryType(String bpmnVariant) {
        this.bpmnVariant = bpmnVariant;
    }

    public String getBpmnVariant() {
        return bpmnVariant;
    }

    public static DeliveryType fromString(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Sposób dostawy jest wymagany (HOME lub LOCKER).");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "HOME", "DOM" -> HOME;
            case "LOCKER", "SKRYTKA" -> LOCKER;
            default -> throw new IllegalArgumentException("Nieobsługiwany sposób dostawy: " + raw);
        };
    }
}
