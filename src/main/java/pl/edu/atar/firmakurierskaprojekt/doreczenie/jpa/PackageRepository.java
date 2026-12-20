package pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

/**
 * Zapewnia dostęp do operacji bazodanowych na encji {@link PackageEntity}.
 *
 * @author Szymon Pawełczyk
 */
public interface PackageRepository extends JpaRepository<PackageEntity, Long> {

    /**
     * Wyszukuje paczkę na podstawie identyfikatora instancji procesu w silniku Camunda.
     *
     * @param processInstanceKey identyfikator instancji procesu Camunda
     * @return obiekt {@link Optional} zawierający paczkę, jeśli została znaleziona
     */
    Optional<PackageEntity> findByProcessInstanceKey(Long processInstanceKey);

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
     * Sprawdza, czy w bazie danych istnieje już paczka o podanym kodzie odbioru.
     *
     * @param pickupCode kod odbioru paczki z automatu paczkowego
     * @return {@code true}, jeśli kod jest już zajęty, w przeciwnym razie {@code false}
     */
    boolean existsByPickupCode(String pickupCode);

    /**
     * Pobiera listę paczek przypisanych do wskazanego kuriera, posortowaną rosnąco
     * według podobszaru oraz identyfikatora paczki.
     *
     * @param assignedCourier nazwa lub identyfikator przypisanego kuriera
     * @return posortowana lista paczek przypisanych do kuriera
     */
    List<PackageEntity> findByAssignedCourierOrderBySubAreaAscIdAsc(String assignedCourier);
}
