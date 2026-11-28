package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorpaczki.service;

/**
 * Definiuje kontrakt obsługi odbioru paczki z punktu przez kuriera i transportu do sortowni.
 *
 * @author Szymon Pawełczyk
 */
public interface CourierPickupService {

    /**
     * Weryfikuje, czy paczka została odebrana przez kuriera do końca następnego dnia
     * od momentu umieszczenia jej w punkcie nadania.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return {@code true}, jeśli paczka została odebrana w terminie, lub {@code false}, jeśli termin został przekroczony
     */
    boolean pickupPackage(Long packageId);
}
