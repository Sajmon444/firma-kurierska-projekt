package pl.edu.atar.firmakurierskaprojekt.jpa;

import io.camunda.client.CamundaClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.DeliveryType;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageSize;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Szymon Pawełczyk
 */
@Tag("common")
@Transactional
@SpringBootTest(properties = "camunda.client.enabled=false")
class RepositoriesIntegrationTest {

    @Autowired
    private PackageRepository packageRepository;

    @Autowired
    private CourierRepository courierRepository;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private CamundaClient camundaClient;

    @BeforeEach
    void setUp() {
        packageRepository.deleteAll();
        courierRepository.deleteAll();
    }

    @Test
    void shouldQueryPackagesBySenderRecipientAndActiveCourierStatusOrder() {
        PackageEntity p1 = packageRepository.save(PackageEntity.builder()
                .senderLogin("alice")
                .recipientName("Bob")
                .recipientPhone("111222333")
                .deliveryType(DeliveryType.HOME)
                .packageSize(PackageSize.MEDIUM)
                .weight(1.0)
                .status(PackageStatus.ASSIGNED_TO_COURIER)
                .labelCode("111111111111")
                .assignedCourier("Kurier-1")
                .subArea("Rejon-05")
                .build());

        PackageEntity p2 = packageRepository.save(PackageEntity.builder()
                .senderLogin("alice")
                .recipientName("Alice Self")
                .recipientPhone("111222333")
                .deliveryType(DeliveryType.HOME)
                .packageSize(PackageSize.SMALL)
                .weight(0.5)
                .status(PackageStatus.ASSIGNED_TO_COURIER)
                .assignedCourier("Kurier-1")
                .subArea("Rejon-02")
                .build());

        PackageEntity alreadyDelivered = packageRepository.save(PackageEntity.builder()
                .senderLogin("charlie")
                .recipientName("Bob")
                .recipientPhone("111222333")
                .deliveryType(DeliveryType.LOCKER)
                .packageSize(PackageSize.LARGE)
                .weight(4.0)
                .status(PackageStatus.DELIVERED)
                .assignedCourier("Kurier-1")
                .subArea("Rejon-01")
                .build());

        assertThat(packageRepository.findBySenderLoginOrderByIdDesc("alice"))
                .extracting(PackageEntity::getId)
                .containsExactly(p2.getId(), p1.getId());

        assertThat(packageRepository.findByRecipientPhoneAndSenderLoginNotOrderByIdDesc("111222333", "alice"))
                .extracting(PackageEntity::getId)
                .containsExactly(alreadyDelivered.getId());

        assertThat(packageRepository.existsByLabelCode("111111111111")).isTrue();
        assertThat(packageRepository.existsByLabelCode("999999999999")).isFalse();

        // Tylko paczki ze statusem ASSIGNED_TO_COURIER są uwzględniane w kolejności załadunku
        assertThat(packageRepository.findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc(
                "Kurier-1", PackageStatus.ASSIGNED_TO_COURIER))
                .extracting(PackageEntity::getId)
                .containsExactly(p2.getId(), p1.getId());
    }

    @Test
    void shouldRespectEntityMaxCapacityAndDecrementLoadSafely() {
        courierRepository.saveAll(List.of(
                CourierEntity.builder().name("K-1").region("Mazowsze").maxCapacity(50).currentLoad(50).build(),
                CourierEntity.builder().name("K-2").region("Mazowsze").maxCapacity(50).currentLoad(25).build(),
                CourierEntity.builder().name("K-3").region("Pomorze").maxCapacity(100).currentLoad(0).build()
        ));

        assertThat(courierRepository.findAvailableByRegionForUpdate("Mazowsze"))
                .extracting(CourierEntity::getName)
                .containsExactly("K-2");

        courierRepository.decrementLoadByName("K-1");
        courierRepository.decrementLoadByName("K-3"); // 0 nie spada poniżej zera
        assertThat(courierRepository.findAvailableByRegionForUpdate("Mazowsze"))
                .extracting(CourierEntity::getName)
                .containsExactlyInAnyOrder("K-1", "K-2");
        assertThat(courierRepository.findByRegion("Pomorze").getFirst().getCurrentLoad()).isZero();

        userRepository.save(User.builder().login("repo_user").phone("777888999").password("hashed").build());
        assertThat(userRepository.existsByLogin("repo_user")).isTrue();
        assertThat(userRepository.existsByPhone("777888999")).isTrue();
    }

    @Test
    void shouldUpdateOnlyProcessInstanceKeyWithoutOverwritingStatusOrLabelCode() {
        PackageEntity saved = packageRepository.save(PackageEntity.builder()
                .senderLogin("alice")
                .recipientName("Bob")
                .recipientPhone("111222333")
                .deliveryType(DeliveryType.HOME)
                .packageSize(PackageSize.MEDIUM)
                .weight(1.5)
                .status(PackageStatus.OUT_FOR_DELIVERY)
                .labelCode("123456789012")
                .build());

        int updatedRows = packageRepository.updateProcessInstanceKey(saved.getId(), 555666777L);

        assertThat(updatedRows).isEqualTo(1);
        PackageEntity reloaded = packageRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getProcessInstanceKey()).isEqualTo(555666777L);
        assertThat(reloaded.getStatus()).isEqualTo(PackageStatus.OUT_FOR_DELIVERY);
        assertThat(reloaded.getLabelCode()).isEqualTo("123456789012");
    }
}
