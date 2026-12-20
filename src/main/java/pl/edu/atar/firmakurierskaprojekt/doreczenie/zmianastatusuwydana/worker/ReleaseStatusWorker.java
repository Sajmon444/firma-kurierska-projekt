package pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryAttemptResult;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryService;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service.ReleaseStatusService;

import java.util.HashMap;
import java.util.Map;

/**
 * Obsługuje zadanie serwisowe zmiany statusu paczki na {@code Wydana do doręczenia}.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReleaseStatusWorker {

    private final ReleaseStatusService releaseStatusService;
    private final HomeDeliveryService homeDeliveryService;

    /**
     * Wykonuje zadanie {@code zmiana_statusu_wydana}, aktualizując status paczki w bazie danych
     * oraz przekazując zmienną {@code wariant} (a dla wariantu {@code DOM} także wynik próby doręczenia)
     * do bramek decyzyjnych procesu.
     *
     * @param packageId identyfikator paczki przekazany w zmiennych procesu
     * @return mapa zmiennych wyjściowych zawierająca status oraz wariant doręczenia
     */
    @JobWorker(type = "zmiana_statusu_wydana")
    public Map<String, Object> handleStatusRelease(@Variable Long packageId) {
        log.info("Uruchomiono worker zmiana_statusu_wydana dla paczki ID: {}.", packageId);
        String wariant = releaseStatusService.markAsOutForDelivery(packageId);

        Map<String, Object> variables = new HashMap<>();
        variables.put("status", "Wydana do doręczenia");
        variables.put("wariant", wariant);

        if ("DOM".equals(wariant)) {
            HomeDeliveryAttemptResult attemptResult = homeDeliveryService.attemptDelivery(packageId);
            variables.put("obecny", attemptResult.obecny());
            variables.put("ponowic", attemptResult.ponowic());
        }

        return variables;
    }
}
