package pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto;

import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;

/**
 * Widok DTO przesyłki zwracany przez API REST bez ujawniania wewnętrznej encji JPA.
 *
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
