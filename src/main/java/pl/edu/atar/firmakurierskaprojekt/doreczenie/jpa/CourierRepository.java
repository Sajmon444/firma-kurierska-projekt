package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Zapewnia dostęp do operacji bazodanowych na encji {@link CourierEntity}.
 *
 * @author Szymon Pawełczyk
 */
public interface CourierRepository extends JpaRepository<CourierEntity, Long> {

    /**
     * Pobiera wszystkich kurierów przypisanych do wskazanego regionu logistycznego.
     *
     * @param region nazwa regionu logistycznego
     * @return lista kurierów działających w danym regionie
     */
    List<CourierEntity> findByRegion(String region);

    /**
     * Pobiera kurierów z danego regionu, których aktualne obciążenie jest mniejsze niż podany limit.
     *
     * @param region      nazwa regionu logistycznego
     * @param maxCapacity maksymalna liczba paczek możliwa do załadunku
     * @return lista dostępnych kurierów z wolnym miejscem
     */
    List<CourierEntity> findByRegionAndCurrentLoadLessThan(String region, int maxCapacity);
}
