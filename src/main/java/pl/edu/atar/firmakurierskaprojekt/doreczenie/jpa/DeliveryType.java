package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import java.util.Locale;

/**
 * Sposób doręczenia przesyłki wraz z mapowaniem na wariant procesu BPMN.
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

    /**
     * Zwraca nazwę wariantu używaną w procesie BPMN ({@code DOM} lub {@code SKRYTKA}).
     *
     * @return kod wariantu BPMN
     */
    public String getBpmnVariant() {
        return bpmnVariant;
    }

    /**
     * Parsuje wartość tekstową (angielską lub polską nazwę wariantu) na stałą {@link DeliveryType}.
     *
     * @param raw wartość wejściowa
     * @return dopasowany sposób doręczenia
     * @throws IllegalArgumentException gdy wartość jest pusta lub nieobsługiwana
     */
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
