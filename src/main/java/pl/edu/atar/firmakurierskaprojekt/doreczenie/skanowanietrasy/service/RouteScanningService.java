package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import java.util.Optional;

/**
 * Definiuje kontrakt skanowania paczki w sortowni oraz wyznaczania jej regionu i trasy.
 *
 * @author Szymon Pawełczyk
 */
public interface RouteScanningService {

    /**
     * Skanuje paczkę w sortowni i wyznacza dla niej region logistyczny oraz trasę docelową.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return obiekt {@link Optional} z wynikiem przydziału trasy lub pusty, jeśli przesyłka została odrzucona
     */
    Optional<RouteAssignment> scanAndAssignRoute(Long packageId);
}
