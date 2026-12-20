package pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.worker;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.UserTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.doreczaniedodomu.service.HomeDeliveryService;

import java.util.List;

/**
 * Okresowo wyszukuje aktywne zadania użytkownika {@code UserTask_PodanieKoduLubPodpisu}
 * w silniku Camunda 8 i uruchamia w tle symulację odbioru paczki od kuriera w profilu {@code dev}.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
@Component
@Profile("dev")
@RequiredArgsConstructor
public class DevHomeDeliveryScheduler {

    private static final String USER_TASK_ELEMENT_ID = "UserTask_PodanieKoduLubPodpisu";

    private final CamundaClient camundaClient;
    private final HomeDeliveryService homeDeliveryService;

    /**
     * Pobiera oczekujące zadania podania kodu PIN lub podpisu kurierowi i przekazuje je do symulacji.
     */
    @Scheduled(fixedDelay = 5000)
    public void pollAndSimulateHomeHandover() {
        try {
            List<UserTask> tasks = camundaClient.newUserTaskSearchRequest()
                    .filter(filter -> filter
                            .elementId(USER_TASK_ELEMENT_ID)
                            .state(UserTaskState.CREATED))
                    .send()
                    .join()
                    .items();

            for (UserTask task : tasks) {
                homeDeliveryService.completeHandover(task.getUserTaskKey(), task.getProcessInstanceKey());
            }
        } catch (Exception e) {
            log.debug("Pominięto odczyt zadań UserTask_PodanieKoduLubPodpisu z Camundy: {}", e.getMessage());
        }
    }
}
