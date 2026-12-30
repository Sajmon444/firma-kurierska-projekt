package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

/**
 * Cykl życia przesyłki w systemie kurierskim.
 *
 * @author Szymon Pawełczyk
 */
public enum PackageStatus {
    REGISTERED("Zarejestrowana"),
    PAID("Opłacona"),
    PLACED_IN_POINT("Umieszczona w punkcie"),
    CANCELLED("Anulowana"),
    DISPATCHED("Nadana"),
    PICKED_UP("Odebrana przez kuriera"),
    PICKUP_EXPIRED("Nieodebrana w terminie"),
    IN_SORTING_CENTER("W sortowni"),
    IN_WAREHOUSE("Zarejestrowana w magazynie"),
    ASSIGNED_TO_COURIER("Przypisana do kuriera"),
    LOADED_IN_VEHICLE("Załadowana do samochodu"),
    OUT_FOR_DELIVERY("Wydana do doręczenia"),
    IN_LOCKER("Umieszczona w skrytce"),
    DELIVERED("Doręczona"),
    RETURNED("Zwrócona");

    private final String label;

    PackageStatus(String label) {
        this.label = label;
    }

    /**
     * Zwraca polską etykietę opisową statusu.
     *
     * @return nazwa statusu wyświetlana użytkownikowi
     */
    public String getLabel() {
        return label;
    }
}
