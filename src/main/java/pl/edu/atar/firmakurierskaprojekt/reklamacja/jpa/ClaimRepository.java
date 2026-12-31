package pl.edu.atar.firmakurierskaprojekt.reklamacja.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * Repozytorium JPA obsługujące zapisy i zapytania dla encji {@link ClaimEntity}.
 *
 * @author Szymon Pawełczyk
 */
public interface ClaimRepository extends JpaRepository<ClaimEntity, Long> {

    /**
     * Pobiera reklamację po ID albo rzuca {@link IllegalArgumentException}.
     *
     * @param claimId ID reklamacji
     * @return encja {@link ClaimEntity}
     * @throws IllegalArgumentException gdy {@code claimId} jest {@code null} lub brak takiego wpisu
     */
    default ClaimEntity getByIdOrThrow(Long claimId) {
        if (claimId == null) {
            throw new IllegalArgumentException("Brak identyfikatora reklamacji (claimId).");
        }
        return findById(claimId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono reklamacji o ID: " + claimId));
    }

    /**
     * Zwraca reklamacje użytkownika, od najnowszej.
     *
     * @param claimantLogin login zgłaszającego
     * @return lista reklamacji
     */
    List<ClaimEntity> findByClaimantLoginOrderByIdDesc(String claimantLogin);

    /**
     * Sprawdza, czy dla podanej przesyłki istnieje już reklamacja w jednym ze wskazanych statusów.
     *
     * @param packageId identyfikator przesyłki
     * @param statuses  zbiór sprawdzanych statusów reklamacji
     * @return {@code true}, jeśli pasujące zgłoszenie już istnieje
     */
    boolean existsByPackageIdAndStatusIn(Long packageId, Collection<ClaimStatus> statuses);

    /**
     * Zapisuje klucz instancji procesu Camundy dla podanej reklamacji.
     *
     * @param id                 ID reklamacji
     * @param processInstanceKey klucz instancji w Camundzie 8
     * @return liczba zaktualizowanych wierszy
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE ClaimEntity c SET c.processInstanceKey = :processInstanceKey WHERE c.id = :id")
    int updateProcessInstanceKey(@Param("id") Long id, @Param("processInstanceKey") Long processInstanceKey);
}
