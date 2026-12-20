package pl.edu.atar.firmakurierskaprojekt.doreczenie.dostarczeniedoskrytki.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Pusta implementacja dostarczenia paczki do skrytki dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdLockerDeliveryService implements LockerDeliveryService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param packageId identyfikator paczki w bazie danych
     */
    @Override
    public void deliverToLocker(Long packageId) {
    }
}
