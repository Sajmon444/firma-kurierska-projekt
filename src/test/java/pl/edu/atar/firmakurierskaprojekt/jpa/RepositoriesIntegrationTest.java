package pl.edu.atar.firmakurierskaprojekt.jpa;

import io.camunda.client.CamundaClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.CourierRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.User;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@Tag("common")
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
    void shouldQueryPackagesBySenderRecipientAndCourierOrder() {
        PackageEntity p1 = packageRepository.save(PackageEntity.builder()
                .senderLogin("alice")
                .recipientName("Bob")
                .recipientPhone("111222333")
                .deliveryType("HOME")
                .packageSize("M")
                .weight(1.0)
                .status("Nadana")
                .labelCode("111111111111")
                .assignedCourier("Kurier-1")
                .subArea("Rejon-05")
                .build());

        PackageEntity p2 = packageRepository.save(PackageEntity.builder()
                .senderLogin("alice")
                .recipientName("Alice Self")
                .recipientPhone("111222333")
                .deliveryType("HOME")
                .packageSize("S")
                .weight(0.5)
                .status("Nadana")
                .assignedCourier("Kurier-1")
                .subArea("Rejon-02")
                .build());

        PackageEntity p3 = packageRepository.save(PackageEntity.builder()
                .senderLogin("charlie")
                .recipientName("Bob")
                .recipientPhone("111222333")
                .deliveryType("LOCKER")
                .packageSize("L")
                .weight(4.0)
                .status("Wydana do doręczenia")
                .build());

        assertThat(packageRepository.findBySenderLoginOrderByIdDesc("alice"))
                .extracting(PackageEntity::getId)
                .containsExactly(p2.getId(), p1.getId());

        assertThat(packageRepository.findByRecipientPhoneAndSenderLoginNotOrderByIdDesc("111222333", "alice"))
                .extracting(PackageEntity::getId)
                .containsExactly(p3.getId());

        assertThat(packageRepository.existsByLabelCode("111111111111")).isTrue();
        assertThat(packageRepository.existsByLabelCode("999999999999")).isFalse();

        assertThat(packageRepository.findByAssignedCourierOrderBySubAreaAscIdAsc("Kurier-1"))
                .extracting(PackageEntity::getId)
                .containsExactly(p2.getId(), p1.getId());
    }

    @Test
    void shouldQueryCouriersByRegionAndCapacityAndUsersByLogin() {
        courierRepository.saveAll(List.of(
                CourierEntity.builder().name("K-1").region("Mazowsze").maxCapacity(100).currentLoad(100).build(),
                CourierEntity.builder().name("K-2").region("Mazowsze").maxCapacity(100).currentLoad(25).build(),
                CourierEntity.builder().name("K-3").region("Pomorze").maxCapacity(100).currentLoad(10).build()
        ));

        assertThat(courierRepository.findByRegion("Mazowsze")).hasSize(2);
        assertThat(courierRepository.findByRegionAndCurrentLoadLessThan("Mazowsze", 100))
                .extracting(CourierEntity::getName)
                .containsExactly("K-2");

        if (!userRepository.existsByLogin("repo_user")) {
            userRepository.save(User.builder().login("repo_user").phone("777888999").password("pass").build());
        }
        assertThat(userRepository.existsByLogin("repo_user")).isTrue();
        assertThat(userRepository.findByLogin("repo_user")).isPresent();
    }

    @Test
    void shouldUpdateOnlyProcessInstanceKeyWithoutOverwritingStatusOrLabelCode() {
        PackageEntity saved = packageRepository.save(PackageEntity.builder()
                .senderLogin("alice")
                .recipientName("Bob")
                .recipientPhone("111222333")
                .deliveryType("HOME")
                .packageSize("M")
                .weight(1.5)
                .status("Wydana do doręczenia")
                .labelCode("123456789012")
                .build());

        int updatedRows = packageRepository.updateProcessInstanceKey(saved.getId(), 555666777L);

        assertThat(updatedRows).isEqualTo(1);
        PackageEntity reloaded = packageRepository.findById(saved.getId()).orElseThrow();
        assertThat(reloaded.getProcessInstanceKey()).isEqualTo(555666777L);
        assertThat(reloaded.getStatus()).isEqualTo("Wydana do doręczenia");
        assertThat(reloaded.getLabelCode()).isEqualTo("123456789012");
    }
}
