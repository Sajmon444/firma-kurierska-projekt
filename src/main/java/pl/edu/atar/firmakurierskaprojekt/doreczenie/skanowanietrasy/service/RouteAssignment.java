package pl.edu.atar.firmakurierskaprojekt.doreczenie.skanowanietrasy.service;

/**
 * Przechowuje wynik wyznaczenia regionu logistycznego oraz trasy docelowej w sortowni.
 *
 * @param region nazwa przypisanego regionu logistycznego
 * @param route  wygenerowany kod trasy docelowej
 * @author Szymon Pawełczyk
 */
public record RouteAssignment(String region, String route) {
}
