package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorzeskrytki.service;

/**
 * Definiuje kontrakt obsługi odbioru paczki ze skrytki automatu paczkowego po wprowadzeniu kodu.
 *
 * @author Szymon Pawełczyk
 */
public interface LockerPickupService {

    /**
     * Realizuje lub symuluje odbiór paczki ze skrytki z uwzględnieniem limitu 48 godzin.
     *
     * @param userTaskKey        identyfikator zadania użytkownika w silniku Camunda
     * @param processInstanceKey identyfikator instancji procesu w silniku Camunda
     * @return {@code true}, jeśli paczka została odebrana w terminie 48 godzin, w przeciwnym razie {@code false}
     */
    boolean processLockerPickup(long userTaskKey, long processInstanceKey);
}
