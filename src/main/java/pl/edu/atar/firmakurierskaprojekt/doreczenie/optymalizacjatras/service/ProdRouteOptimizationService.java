package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

/**
 * Pusta implementacja optymalizacji tras i przypisania kuriera dla profilu produkcyjnego ({@code prod}).
 *
 * @author Szymon Pawełczyk
 */
@Service
@Profile("prod")
public class ProdRouteOptimizationService implements RouteOptimizationService {

    /**
     * Pozostaje pusta w profilu produkcyjnym i nie wykonuje żadnych operacji.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return pusty wynik optymalizacji trasy
     */
    @Override
    public RouteOptimizationResult optimizeAndAssignCourier(Long packageId) {
        return new RouteOptimizationResult("", "", 0);
    }
}
