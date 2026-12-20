package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Pusta implementacja rozładunku i rejestracji paczki w magazynie dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdWarehouseUnloadingService implements WarehouseUnloadingService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param packageId identyfikator paczki w bazie danych
     */
    @Override
    public void unloadAndRegisterInWarehouse(Long packageId) {
    }
}
