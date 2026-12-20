package pl.edu.atar.firmakurierskaprojekt.doreczenie.optymalizacjatras.service;

/**
 * Przechowuje wynik optymalizacji trasy oraz przypisania paczki do kuriera.
 *
 * @param courierName   nazwa przypisanego kuriera
 * @param subArea       wyznaczony podobszar doręczenia w ramach regionu
 * @param deliveryOrder kolejność doręczenia paczki na trasie kuriera
 * @author Szymon Pawełczyk
 */
public record RouteOptimizationResult(String courierName, String subArea, int deliveryOrder) {
}
