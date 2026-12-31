package pl.edu.atar.firmakurierskaprojekt.exceptionhandling.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

/**
 * Repozytorium JPA obsługujące zapisy i zapytania dla encji {@link DeliveryExceptionEntity}.
 *
 * @author Szymon Pawełczek
 */
public interface DeliveryExceptionRepository extends JpaRepository<DeliveryExceptionEntity, Long> {

    /**
     * Pobiera zgłoszenie wyjątku po ID albo rzuca {@link IllegalArgumentException}.
     *
     * @param exceptionId ID zgłoszenia wyjątku
     * @return encja {@link DeliveryExceptionEntity}
     * @throws IllegalArgumentException gdy {@code exceptionId} jest {@code null} lub brak takiego wpisu
     */
    default DeliveryExceptionEntity getByIdOrThrow(Long exceptionId) {
        if (exceptionId == null) {
            throw new IllegalArgumentException("Brak identyfikatora zgłoszenia wyjątku (exceptionId).");
        }
        return findById(exceptionId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono zgłoszenia wyjątku o ID: " + exceptionId));
    }

    /**
     * Wyszukuje zgłoszenie wyjątku po {@code exceptionId}, a gdy nie zostało podane — zwraca najnowsze
     * zgłoszenie powiązane z podanym identyfikatorem paczki {@code packageId}.
     *
     * @param exceptionId opcjonalny identyfikator zgłoszenia wyjątku
     * @param packageId   opcjonalny identyfikator paczki
     * @return znaleziona encja {@link DeliveryExceptionEntity}
     * @throws IllegalArgumentException gdy nie podano żadnego identyfikatora lub zgłoszenie nie istnieje
     */
    default DeliveryExceptionEntity resolveOrThrow(Long exceptionId, Long packageId) {
        if (exceptionId != null) {
            return getByIdOrThrow(exceptionId);
        }
        if (packageId != null) {
            return findByPackageIdOrderByIdDesc(packageId).stream()
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Nie znaleziono zgłoszenia wyjątku dla paczki o ID: " + packageId));
        }
        throw new IllegalArgumentException("Wymagany identyfikator zgłoszenia wyjątku (exceptionId) lub paczki (id_paczki).");
    }

    /**
     * Sprawdza, czy dla wskazanej przesyłki istnieje już zgłoszenie wyjątku w jednym z podanych statusów.
     *
     * @param packageId identyfikator przesyłki
     * @param statuses  zbiór sprawdzanych statusów
     * @return {@code true}, jeśli pasujące zgłoszenie istnieje
     */
    boolean existsByPackageIdAndStatusIn(Long packageId, Collection<DeliveryExceptionStatus> statuses);

    /**
     * Zwraca zgłoszenia wyjątków dla podanego użytkownika, od najnowszego.
     *
     * @param reportedByLogin login osoby zgłaszającej wyjątek
     * @return lista zgłoszeń wyjątków
     */
    List<DeliveryExceptionEntity> findByReportedByLoginOrderByIdDesc(String reportedByLogin);

    /**
     * Zwraca zgłoszenia wyjątków dla podanej paczki, od najnowszego.
     *
     * @param packageId ID paczki
     * @return lista zgłoszeń wyjątków
     */
    List<DeliveryExceptionEntity> findByPackageIdOrderByIdDesc(Long packageId);

    /**
     * Zapisuje klucz instancji procesu Camundy dla podanego zgłoszenia wyjątku.
     *
     * @param id                 ID zgłoszenia wyjątku
     * @param processInstanceKey klucz instancji w Camundzie 8
     * @return liczba zaktualizowanych wierszy
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE DeliveryExceptionEntity e SET e.processInstanceKey = :processInstanceKey WHERE e.id = :id")
    int updateProcessInstanceKey(@Param("id") Long id, @Param("processInstanceKey") Long processInstanceKey);
}
