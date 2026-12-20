package pl.edu.atar.firmakurierskaprojekt.doreczenie.rozladunekimagazyn.service;

/**
 * Definiuje kontrakt obsługi rozładunku paczki oraz rejestracji jej na stanie magazynowym
 * w docelowym oddziale.
 *
 * @author Szymon Pawełczyk
 */
public interface WarehouseUnloadingService {

    /**
     * Realizuje przyjęcie paczki w magazynie docelowym, rozładunek oraz zmianę jej statusu
     * na {@code Zarejestrowana w magazynie}.
     *
     * @param packageId identyfikator paczki w bazie danych
     */
    void unloadAndRegisterInWarehouse(Long packageId);
}
