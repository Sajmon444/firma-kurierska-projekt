package pl.edu.atar.firmakurierskaprojekt.doreczenie.zakonczeniedoreczenia.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@ExtendWith(MockitoExtension.class)
class DeliveryCompletionServiceTest {

    @Mock
    private PackageRepository packageRepository;

    @Mock
    private CourierRepository courierRepository;

    @Test
    void shouldRetryHomeDeliveryOnceAndStopAfterSecondAbsentAttempt() {
        PackageEntity pkg = PackageEntity.builder()
                .id(1L)
                .status(PackageStatus.OUT_FOR_DELIVERY)
                .assignedCourier("Kurier-MALOPOLSKA-02")
                .build();
        when(packageRepository.getByIdOrThrow(1L)).thenReturn(pkg);

        DeliveryCompletionService absentService = new DeliveryCompletionService(packageRepository, courierRepository, () -> false);

        var attempt1 = absentService.attemptHomeDelivery(1L);
        assertThat(attempt1.recipientPresent()).isFalse();
        assertThat(attempt1.retry()).isTrue();
        assertThat(attempt1.attemptCount()).isEqualTo(1);

        var attempt2 = absentService.attemptHomeDelivery(1L);
        assertThat(attempt2.recipientPresent()).isFalse();
        assertThat(attempt2.retry()).isFalse();
        assertThat(attempt2.attemptCount()).isEqualTo(2);
    }

    @Test
    void shouldGenerateLockerCodeIdempotentlyAndReleaseCourierLoadOnceOnDeliveryOrReturn() {
        PackageEntity lockerPkg = PackageEntity.builder()
                .id(2L)
                .lockerCode("KRA01M")
                .assignedCourier("Kurier-MALOPOLSKA-02")
                .status(PackageStatus.OUT_FOR_DELIVERY)
                .build();
        when(packageRepository.getByIdOrThrow(2L)).thenReturn(lockerPkg);

        DeliveryCompletionService service = new DeliveryCompletionService(packageRepository, courierRepository, () -> true);
        String code1 = service.placeInLockerAndSendCode(2L);
        String code2 = service.placeInLockerAndSendCode(2L);

        assertThat(code1).matches("\\d{6}").isEqualTo(code2);
        assertThat(lockerPkg.getStatus()).isEqualTo(PackageStatus.IN_LOCKER);

        service.confirmDelivery(2L);
        service.confirmDelivery(2L);
        assertThat(lockerPkg.getStatus()).isEqualTo(PackageStatus.DELIVERED);
        verify(courierRepository, times(1)).decrementLoadByName("Kurier-MALOPOLSKA-02");

        PackageEntity returnPkg = PackageEntity.builder()
                .id(3L)
                .assignedCourier("Kurier-MAZOWSZE-02")
                .status(PackageStatus.OUT_FOR_DELIVERY)
                .build();
        when(packageRepository.getByIdOrThrow(3L)).thenReturn(returnPkg);

        service.processReturn(3L);
        service.processReturn(3L);
        assertThat(returnPkg.getStatus()).isEqualTo(PackageStatus.RETURNED);
        verify(courierRepository, times(1)).decrementLoadByName("Kurier-MAZOWSZE-02");
    }
}
