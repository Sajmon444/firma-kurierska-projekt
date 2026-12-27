package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto;

import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;

/**
 * Widok DTO przesyłki zwracany przez API REST bez ujawniania encji JPA.
 *
 * @param id              identyfikator przesyłki
 * @param recipientName   imię i nazwisko odbiorcy
 * @param recipientPhone  numer telefonu odbiorcy
 * @param deliveryType    nazwa sposobu doręczenia ({@code HOME} lub {@code LOCKER})
 * @param street          ulica i numer domu dla dostawy pod adres
 * @param postalCode      kod pocztowy dla dostawy pod adres
 * @param city            miejscowość dla dostawy pod adres
 * @param lockerCode      kod paczkomatu dla dostawy do skrytki
 * @param lockerCity      miejscowość paczkomatu
 * @param packageSize     gabaryt przesyłki
 * @param weight          waga przesyłki w kilogramach
 * @param labelCode       kod etykiety przewozowej
 * @param region          wyznaczony region logistyczny
 * @param route           wyznaczony kod trasy
 * @param assignedCourier nazwa przypisanego kuriera
 * @param subArea         podobszar doręczenia
 * @param deliveryOrder   kolejność doręczenia na trasie kuriera
 * @param pickupCode      kod odbioru ze skrytki
 * @param status          etykieta aktualnego statusu przesyłki
 * @author Szymon Pawełczyk
 */
public record PackageSummaryDto(
        Long id,
        String recipientName,
        String recipientPhone,
        String deliveryType,
        String street,
        String postalCode,
        String city,
        String lockerCode,
        String lockerCity,
        String packageSize,
        double weight,
        String labelCode,
        String region,
        String route,
        String assignedCourier,
        String subArea,
        Integer deliveryOrder,
        String pickupCode,
        String status
) {
    /**
     * Mapuje encję przesyłki na obiekt DTO.
     *
     * @param entity encja {@link PackageEntity}
     * @return odpowiednik DTO
     */
    public static PackageSummaryDto from(PackageEntity entity) {
        return new PackageSummaryDto(
                entity.getId(),
                entity.getRecipientName(),
                entity.getRecipientPhone(),
                entity.getDeliveryType().name(),
                entity.getStreet(),
                entity.getPostalCode(),
                entity.getCity(),
                entity.getLockerCode(),
                entity.getLockerCity(),
                entity.getPackageSize().name(),
                entity.getWeight(),
                entity.getLabelCode(),
                entity.getRegion(),
                entity.getRoute(),
                entity.getAssignedCourier(),
                entity.getSubArea(),
                entity.getDeliveryOrder(),
                entity.getPickupCode(),
                entity.getStatus().getLabel()
        );
    }
}
