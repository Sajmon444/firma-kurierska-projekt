package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto;

/**
 * Obiekt wejściowy żądania nadania paczki.
 *
 * @author Szymon Pawełczyk
 */
public record PackageDispatchRequest(
        String recipientName,
        String recipientPhone,
        String recipientEmail,
        String deliveryType,
        String street,
        String postalCode,
        String city,
        String lockerCode,
        String lockerCity,
        String packageSize,
        Double weight,
        String notes
) {
}
