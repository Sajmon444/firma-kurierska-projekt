package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorzeskrytki.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Pusta implementacja odbioru paczki ze skrytki dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdLockerPickupService implements LockerPickupService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param userTaskKey        identyfikator zadania użytkownika w silniku Camunda
     * @param processInstanceKey identyfikator instancji procesu w silniku Camunda
     * @return zawsze {@code false}
     */
    @Override
    public boolean processLockerPickup(long userTaskKey, long processInstanceKey) {
        return false;
    }
}
