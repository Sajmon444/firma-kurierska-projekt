package pl.edu.atar.firmakurierskaprojekt.doreczenie.dostarczeniedoskrytki.service;

/**
 * Definiuje kontrakt obsługi dostarczenia paczki do skrytki automatu paczkowego przez kuriera.
 *
 * @author Szymon Pawełczyk
 */
public interface LockerDeliveryService {

    /**
     * Rejestruje dostarczenie paczki do skrytki, zapisuje kuriera realizującego doręczenie,
     * zmienia status paczki oraz zmniejsza liczbę paczek przewożonych przez kuriera.
     *
     * @param packageId identyfikator paczki w bazie danych
     */
    void deliverToLocker(Long packageId);
}
