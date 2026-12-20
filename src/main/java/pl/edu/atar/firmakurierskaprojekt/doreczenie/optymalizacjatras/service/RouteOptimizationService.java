package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

/**
 * Definiuje kontrakt optymalizacji trasy doręczenia oraz przypisania paczki do wolnego kuriera.
 *
 * @author Szymon Pawełczyk
 */
public interface RouteOptimizationService {

    /**
     * Przypisuje paczkę do wolnego kuriera w regionie i wyznacza kolejność jej doręczenia.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return obiekt {@link RouteOptimizationResult} zawierający dane przydziału kuriera i kolejność na trasie
     */
    RouteOptimizationResult optimizeAndAssignCourier(Long packageId);
}
