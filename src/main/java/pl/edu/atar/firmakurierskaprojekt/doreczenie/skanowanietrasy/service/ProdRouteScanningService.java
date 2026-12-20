package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Pusta implementacja skanowania i wyznaczania trasy dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdRouteScanningService implements RouteScanningService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return pusty wynik przydziału trasy opakowany w {@link Optional}
     */
    @Override
    public Optional<RouteAssignment> scanAndAssignRoute(Long packageId) {
        return Optional.of(new RouteAssignment("", ""));
    }
}
