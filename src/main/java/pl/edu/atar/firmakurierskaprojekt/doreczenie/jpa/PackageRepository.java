package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Repozytorium JPA dla encji {@link PackageEntity}.
 *
 * @author Szymon Pawełczyk
 */
public interface PackageRepository extends JpaRepository<PackageEntity, Long> {

    /**
     * Pobiera paczkę o podanym identyfikatorze lub rzuca {@link IllegalArgumentException}.
     *
     * @param packageId identyfikator paczki
     * @return znaleziona encja {@link PackageEntity}
     * @throws IllegalArgumentException gdy identyfikator jest {@code null} lub paczka nie istnieje
     */
    default PackageEntity getByIdOrThrow(Long packageId) {
        if (packageId == null) {
            throw new IllegalArgumentException("Brak identyfikatora paczki (packageId).");
        }
        return findById(packageId)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono paczki o ID: " + packageId));
    }

    /**
     * Zwraca paczki nadane przez użytkownika, posortowane malejąco po identyfikatorze.
     *
     * @param senderLogin login nadawcy
     * @return lista przesyłek nadanych
     */
    List<PackageEntity> findBySenderLoginOrderByIdDesc(String senderLogin);

    /**
     * Zwraca paczki adresowane na podany numer telefonu, nadane przez innego użytkownika.
     *
     * @param recipientPhone znormalizowany numer telefonu odbiorcy
     * @param senderLogin    login wykluczonego nadawcy
     * @return lista przesyłek oczekiwanych
     */
    List<PackageEntity> findByRecipientPhoneAndSenderLoginNotOrderByIdDesc(String recipientPhone, String senderLogin);

    /**
     * Sprawdza, czy istnieje paczka z podanym kodem etykiety przewozowej.
     *
     * @param labelCode kod etykiety
     * @return {@code true}, jeśli kod jest już zajęty
     */
    boolean existsByLabelCode(String labelCode);

    /**
     * Zwraca paczki przypisane do kuriera w podanym statusie, posortowane po podobszarze i identyfikatorze.
     *
     * @param assignedCourier nazwa kuriera
     * @param status          status przesyłek
     * @return lista pasujących przesyłek
     */
    List<PackageEntity> findByAssignedCourierAndStatusOrderBySubAreaAscIdAsc(
            String assignedCourier,
            PackageStatus status
    );

    /**
     * Wyszukuje paczki powiązane z podanymi kluczami instancji procesu Camunda.
     *
     * @param processInstanceKeys lista kluczy instancji procesu
     * @return lista pasujących przesyłek
     */
    List<PackageEntity> findByProcessInstanceKeyIn(List<Long> processInstanceKeys);

    /**
     * Zapisuje klucz instancji procesu BPMN dla wskazanej paczki.
     *
     * @param id                 identyfikator paczki
     * @param processInstanceKey klucz instancji procesu w Camundzie 8
     * @return liczba zaktualizowanych rekordów
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("UPDATE PackageEntity p SET p.processInstanceKey = :processInstanceKey WHERE p.id = :id")
    int updateProcessInstanceKey(@Param("id") Long id, @Param("processInstanceKey") Long processInstanceKey);
}
