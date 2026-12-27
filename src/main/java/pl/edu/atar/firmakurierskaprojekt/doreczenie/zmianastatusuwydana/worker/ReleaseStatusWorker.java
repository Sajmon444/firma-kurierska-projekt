package pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.worker;

import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.Variable;
import io.camunda.client.exception.CamundaError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.zmianastatusuwydana.service.ReleaseStatusService;

import java.time.Duration;
import java.util.Map;

/**
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReleaseStatusWorker {

    private final ReleaseStatusService releaseStatusService;

    @JobWorker(
            type = "zmiana_statusu_wydana",
            fetchVariables = {"packageId"},
            timeout = 30_000L,
            retryBackoff = 5_000L
    )
    public Map<String, Object> handleStatusRelease(@Variable Long packageId) {
        log.info("Uruchomiono worker zmiana_statusu_wydana dla paczki ID: {}.", packageId);
        try {
            String wariant = releaseStatusService.markAsOutForDelivery(packageId);
            return Map.of(
                    "status", PackageStatus.OUT_FOR_DELIVERY.getLabel(),
                    "wariant", wariant
            );
        } catch (IllegalArgumentException ex) {
            throw CamundaError.jobError(ex.getMessage(), Map.of(), 0, Duration.ZERO, ex);
        }
    }
}
