package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

import java.util.Optional;

/**
 * Definiuje kontrakt skanowania paczki w sortowni oraz wyznaczania jej trasy.
 *
 * @author Szymon Pawełczyk
 */
public interface RouteScanningService {

    /**
     * Skanuje paczkę w sortowni i wyznacza dla niej trasę docelową.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return obiekt {@link Optional} z wyznaczoną trasą lub pusty, jeśli przesyłka została odrzucona
     */
    Optional<String> scanAndAssignRoute(Long packageId);
}
