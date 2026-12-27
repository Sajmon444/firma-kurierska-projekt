package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * @author Szymon Pawełczyk
 */
public interface PackageRepository extends JpaRepository<PackageEntity, Long> {

    default PackageEntity getByIdOrThrow(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }
        return findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));
    }

    List<PackageEntity> findBySenderLoginOrderByIdDesc(String senderLogin);

    List<PackageEntity> findByRecipientPhoneAndSenderLoginNotOrderByIdDesc(String recipientPhone, String senderLogin);

    boolean existsByLabelCode(String labelCode);

    List<PackageEntity> findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc(
            String assignedCourier,
            PackageStatus status
    );

    List<PackageEntity> findByProcessInstanceKeyIn(List<Long> processInstanceKeys);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE PackageEntity p SET p.processInstanceKey = :processInstanceKey WHERE p.id = :id")
    int updateProcessInstanceKey(@Param("id") Long id, @Param("processInstanceKey") Long processInstanceKey);
}
