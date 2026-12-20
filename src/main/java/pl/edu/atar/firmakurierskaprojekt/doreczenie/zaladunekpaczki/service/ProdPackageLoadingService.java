package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Pusta implementacja załadunku paczki do samochodu dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdPackageLoadingService implements PackageLoadingService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param packageId identyfikator paczki w bazie danych
     */
    @Override
    public void loadPackageIntoVehicle(Long packageId) {
    }
}
