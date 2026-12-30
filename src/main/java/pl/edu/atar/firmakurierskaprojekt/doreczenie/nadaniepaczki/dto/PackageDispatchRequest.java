package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto;

/**
 * Dane wejściowe żądania nadania paczki.
 *
 * @param recipientName  imię i nazwisko odbiorcy
 * @param recipientPhone numer telefonu odbiorcy
 * @param recipientEmail opcjonalny adres e-mail odbiorcy
 * @param deliveryType   sposób doręczenia ({@code HOME}/{@code DOM} lub {@code LOCKER}/{@code SKRYTKA})
 * @param street         ulica i numer domu (wymagane dla {@code HOME})
 * @param postalCode     kod pocztowy w formacie {@code 00-000} (wymagane dla {@code HOME})
 * @param city           miejscowość doręczenia (wymagane dla {@code HOME})
 * @param lockerCode     kod paczkomatu (wymagane dla {@code LOCKER})
 * @param lockerCity     miejscowość paczkomatu (wymagane dla {@code LOCKER})
 * @param packageSize    gabaryt paczki ({@code SMALL}/{@code S}, {@code MEDIUM}/{@code M}, {@code LARGE}/{@code L})
 * @param weight         waga paczki w kilogramach
 * @param notes          opcjonalne uwagi dla kuriera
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
