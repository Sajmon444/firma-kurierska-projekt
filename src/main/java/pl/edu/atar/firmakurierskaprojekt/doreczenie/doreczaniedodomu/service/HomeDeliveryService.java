package pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service;

/**
 * Definiuje kontrakt obsługi prób doręczenia paczki pod adres domowy oraz odbioru
 * za pomocą kodu PIN lub podpisu u kuriera.
 *
 * @author Szymon Pawełczyk
 */
public interface HomeDeliveryService {

    /**
     * Realizuje lub symuluje próbę doręczenia paczki pod adres domowy wraz z obsługą pętli ponowień.
     *
     * @param packageId identyfikator paczki w bazie danych
     * @return wynik próby doręczenia określający dalszą ścieżkę w bramkach BPMN
     */
    HomeDeliveryAttemptResult attemptDelivery(Long packageId);

    /**
     * Realizuje lub symuluje podanie kodu PIN lub podpisu kurierowi oraz zamknięcie zadania użytkownika.
     *
     * @param userTaskKey        identyfikator zadania użytkownika w silniku Camunda
     * @param processInstanceKey identyfikator instancji procesu w silniku Camunda
     */
    void completeHandover(long userTaskKey, long processInstanceKey);
}
