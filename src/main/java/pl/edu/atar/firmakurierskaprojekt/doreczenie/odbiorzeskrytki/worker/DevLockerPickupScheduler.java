package pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorzeskrytki.worker;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.UserTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.odbiorzeskrytki.service.LockerPickupService;

import java.util.List;

/**
 * Okresowo wyszukuje aktywne zadania użytkownika {@code UserTask_WprowadzenieKoduIOdebraniePaczki}
 * w silniku Camunda 8 i uruchamia w tle symulację odbioru paczki ze skrytki w profilu {@code dev}.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@Profile("dev")
@EnableScheduling
@RequiredArgsConstructor
public class DevLockerPickupScheduler {

    private static final String USER_TASK_ELEMENT_ID = "UserTask_WprowadzenieKoduIOdebraniePaczki";

    private final CamundaClient camundaClient;
    private final LockerPickupService lockerPickupService;

    /**
     * Pobiera oczekujące zadania odbioru ze skrytki i przekazuje je do symulacji odbioru.
     */
    @Scheduled(fixedDelay = 5000)
    public void pollAndSimulateLockerPickups() {
        try {
            List<UserTask> tasks = camundaClient.newUserTaskSearchRequest()
                    .filter(filter -> filter
                            .elementId(USER_TASK_ELEMENT_ID)
                            .state(UserTaskState.CREATED))
                    .send()
                    .join()
                    .items();

            for (UserTask task : tasks) {
                lockerPickupService.processLockerPickup(task.getUserTaskKey(), task.getProcessInstanceKey());
            }
        } catch (Exception e) {
            log.debug("Pominięto odczyt zadań UserTask z Camundy: {}", e.getMessage());
        }
    }
}
