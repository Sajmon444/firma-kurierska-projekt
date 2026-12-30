package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * Repozytorium JPA dla encji {@link CourierEntity}.
 *
 * @author Szymon Pawełczyk
 */
public interface CourierRepository extends JpaRepository<CourierEntity, Long> {

    /**
     * Zwraca kurierów przypisanych do podanego regionu.
     *
     * @param region nazwa regionu logistycznego
     * @return lista kurierów z regionu
     */
    List<CourierEntity> findByRegion(String region);

    /**
     * Pobiera z blokadą pesymistyczną kurierów z regionu, którzy nie osiągnęli maksymalnego obciążenia.
     *
     * @param region nazwa regionu logistycznego
     * @return lista dostępnych kurierów
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM CourierEntity c WHERE c.region = :region AND c.currentLoad < c.maxCapacity")
    List<CourierEntity> findAvailableByRegionForUpdate(@Param("region") String region);

    /**
     * Zmniejsza bieżące obciążenie kuriera o 1, nie schodząc poniżej zera.
     *
     * @param name unikalna nazwa kuriera
     * @return liczba zaktualizowanych rekordów
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("UPDATE CourierEntity c SET c.currentLoad = CASE WHEN c.currentLoad > 0 THEN c.currentLoad - 1 ELSE 0 END WHERE c.name = :name")
    int decrementLoadByName(@Param("name") String name);
}
