package pl.edu.atar.firmakurierskaprojekt.doreczenie.umieszczeniepaczki.service;

/**
 * Definiuje kontrakt obsługi umieszczenia paczki w punkcie nadania z limitem czasu 3 dni.
 *
 * @author Szymon Pawełczyk
 */
public interface PackagePlacementService {

    /**
     * Weryfikuje, czy nadawca umieścił paczkę w punkcie nadania w wymaganym terminie 3 dni.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli paczka została umieszczona w terminie, lub {@code false}, jeśli została anulowana
     */
    boolean confirmPackagePlaced(Long packageId);
}
