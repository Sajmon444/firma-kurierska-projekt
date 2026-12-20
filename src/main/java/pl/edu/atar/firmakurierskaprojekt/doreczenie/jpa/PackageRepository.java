package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Zapewnia dostęp do operacji bazodanowych na encji {@link PackageEntity}.
 *
 * @author Szymon Pawełczyk
 */
public interface PackageRepository extends JpaRepository<PackageEntity, Long> {

    /**
     * Pobiera listę paczek nadanych przez wskazanego użytkownika, posortowaną od najnowszych.
     *
     * @param senderLogin login nadawcy paczki
     * @return lista paczek nadanych przez użytkownika
     */
    List<PackageEntity> findBySenderLoginOrderByIdDesc(String senderLogin);

    /**
     * Pobiera listę paczek przypisanych do podanego numeru telefonu odbiorcy,
     * z wykluczeniem paczek nadanych przez tego samego użytkownika, posortowaną od najnowszych.
     *
     * @param recipientPhone numer telefonu odbiorcy
     * @param senderLogin    login użytkownika, którego własne paczki mają zostać pominięte
     * @return lista paczek oczekujących wysłanych przez innych użytkowników
     */
    List<PackageEntity> findByRecipientPhoneAndSenderLoginNotOrderByIdDesc(String recipientPhone, String senderLogin);

    /**
     * Sprawdza, czy w bazie danych istnieje już paczka o podanym kodzie etykiety przewozowej.
     *
     * @param labelCode kod etykiety przewozowej
     * @return {@code true}, jeśli kod jest już zajęty, w przeciwnym razie {@code false}
     */
    boolean existsByLabelCode(String labelCode);

    /**
     * Pobiera listę paczek przypisanych do wskazanego kuriera, posortowaną rosnąco
     * według podobszaru oraz identyfikatora paczki.
     *
     * @param assignedCourier nazwa lub identyfikator przypisanego kuriera
     * @return posortowana lista paczek przypisanych do kuriera
     */
    List<PackageEntity> findByAssignedCourierOrderBySubAreaAscIdAsc(String assignedCourier);

    /**
     * Atomowo aktualizuje wyłącznie identyfikator instancji procesu Camunda dla wskazanej paczki,
     * bez nadpisywania pozostałych pól modyfikowanych współbieżnie przez workery.
     *
     * @param id                 identyfikator paczki w bazie danych
     * @param processInstanceKey identyfikator instancji procesu w Camundzie
     * @return liczba zaktualizowanych wierszy
     */
    @Modifying
    @Transactional
    @Query("UPDATE PackageEntity p SET p.processInstanceKey = :processInstanceKey WHERE p.id = :id")
    int updateProcessInstanceKey(@Param("id") Long id, @Param("processInstanceKey") Long processInstanceKey);
}
