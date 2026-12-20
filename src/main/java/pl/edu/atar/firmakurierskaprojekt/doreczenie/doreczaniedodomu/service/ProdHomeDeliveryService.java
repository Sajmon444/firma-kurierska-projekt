package pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Pusta implementacja doręczenia pod adres domowy dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdHomeDeliveryService implements HomeDeliveryService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wynik wskazujący brak obecności i brak ponowienia
     */
    @Override
    public HomeDeliveryAttemptResult attemptDelivery(Long packageId) {
        return new HomeDeliveryAttemptResult(false, false);
    }

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param userTaskKey        identyfikator zadania użytkownika w silniku Camunda
     * @param processInstanceKey identyfikator instancji procesu w silniku Camunda
     */
    @Override
    public void completeHandover(long userTaskKey, long processInstanceKey) {
    }
}
