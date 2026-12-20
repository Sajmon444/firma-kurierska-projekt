package pl.edu.atar.firmakurierskaprojekt.doreczenie.zaladunekpaczki.service;

/**
 * Definiuje kontrakt obsługi załadunku paczki do samochodu kurierskiego.
 *
 * @author Szymon Pawełczyk
 */
public interface PackageLoadingService {

    /**
     * Rejestruje załadunek paczki do samochodu przypisanego kuriera i aktualizuje jej status.
     *
     * @param packageId identyfikator paczki w bazie danych
     */
    void loadPackageIntoVehicle(Long packageId);
}
