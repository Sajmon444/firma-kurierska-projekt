package pl.edu.atar.firmakurierskaprojekt;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.search.enums.UserTaskState;
import io.camunda.client.api.search.response.UserTask;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageStatus;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.dto.PackageDispatchRequest;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.service.UserRegistrationService;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Samodzielny runner do testowania na żywo z uruchomionym silnikiem Camunda 8 (Self-Managed).
 * Automatycznie symuluje UserTaski i losuje różne scenariusze zakończenia procesów.
 *
 * @author Szymon Pawełczyk
 */
@Slf4j
public class CamundaLiveScenarioRunner {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final Set<PackageStatus> TERMINAL_STATUSES = EnumSet.of(
            PackageStatus.DELIVERED,
            PackageStatus.RETURNED,
            PackageStatus.CANCELLED,
            PackageStatus.PICKUP_EXPIRED
    );

    private record Scenario(
            String name,
            String senderLogin,
            String senderPhone,
            PackageDispatchRequest request
    ) {
    }

    public static void main(String[] args) throws Exception {
        log.info("Uruchamianie aplikacji oraz symulatora wielu użytkowników dla Camunda 8...");
        List<String> appArgs = new ArrayList<>(List.of(
                "--app.bpmn.retry-delay=PT2S",
                "--app.bpmn.locker-pickup-timeout=PT6S"
        ));
        appArgs.addAll(List.of(args));

        ConfigurableApplicationContext context = SpringApplication.run(
                FirmaKurierskaProjektApplication.class,
                appArgs.toArray(String[]::new)
        );

        UserRegistrationService registrationService = context.getBean(UserRegistrationService.class);
        UserRepository userRepository = context.getBean(UserRepository.class);
        PackageDispatchService dispatchService = context.getBean(PackageDispatchService.class);
        PackageRepository packageRepository = context.getBean(PackageRepository.class);
        CamundaClient camundaClient = context.getBean(CamundaClient.class);

        List<Scenario> scenarios = buildRandomizedScenarios();
        registerScenarioUsers(registrationService, userRepository, scenarios);

        log.info("Startowanie {} równoległych procesów doręczenia w Camunda 8...", scenarios.size());
        List<Long> instanceKeys = startScenariosConcurrently(dispatchService, scenarios);

        log.info("Uruchomiono {} instancji procesów: {}", instanceKeys.size(), instanceKeys);
        monitorAndSimulateUntilCompletion(camundaClient, packageRepository, instanceKeys, Duration.ofSeconds(90));
        printSummaryTable(packageRepository, instanceKeys);

        log.info("Symulacja zakończona. Naciśnij ENTER w konsoli, aby zatrzymać aplikację.");
        System.in.read();
        SpringApplication.exit(context, () -> 0);
    }

    private static List<Scenario> buildRandomizedScenarios() {
        List<Scenario> scenarios = new ArrayList<>(List.of(
                new Scenario("DOM_Krakow_Malopolska", "user_krk", "501000001", new PackageDispatchRequest(
                        "Jan Kowalski", "601000001", "krk@example.com", "HOME", "Floriańska 10", "31-021", "Kraków", null, null, "MEDIUM", 2.5, "DOM Kraków")),
                new Scenario("DOM_Wroclaw_DolnySlask", "user_wro", "501000002", new PackageDispatchRequest(
                        "Anna Nowak", "601000002", "wro@example.com", "HOME", "Świdnicka 5", "50-066", "Wrocław", null, null, "LARGE", 7.2, "DOM Wrocław")),
                new Scenario("DOM_Gdansk_Pomorze", "user_gda", "501000003", new PackageDispatchRequest(
                        "Piotr Wiśniewski", "601000003", "gda@example.com", "HOME", "Długa 12", "80-827", "Gdańsk", null, null, "SMALL", 0.9, "DOM Gdańsk")),
                new Scenario("DOM_Lodz_PolskieZnaki", "user_lod", "501000004", new PackageDispatchRequest(
                        "Ewa Zielińska", "601000004", "lod@example.com", "HOME", "Piotrkowska 44", "90-001", "Łódź", null, null, "MEDIUM", 3.1, "DOM Łódź")),
                new Scenario("SKRYTKA_Warszawa_Mazowsze", "user_waw", "501000005", new PackageDispatchRequest(
                        "Marek Wójcik", "601000005", "waw@example.com", "LOCKER", null, null, null, "WAW01M", "Warszawa", "SMALL", 1.1, "SKRYTKA Warszawa")),
                new Scenario("SKRYTKA_Poznan_Wielkopolska", "user_poz", "501000006", new PackageDispatchRequest(
                        "Kasia Kamińska", "601000006", "poz@example.com", "LOCKER", null, null, null, "POZ15A", "Poznań", "MEDIUM", 4.0, "SKRYTKA Poznań")),
                new Scenario("SKRYTKA_Katowice_Slask", "user_kat", "501000007", new PackageDispatchRequest(
                        "Tomek Lewandowski", "601000007", "kat@example.com", "LOCKER", null, null, null, "KAT08B", "Katowice", "LARGE", 9.5, "SKRYTKA Katowice")),
                new Scenario("KOD_Podkarpacie_35", "user_rze", "501000008", new PackageDispatchRequest(
                        "Ola Dąbrowska", "601000008", "rze@example.com", "HOME", "Polna 3", "35-100", "MałaWieś", null, null, "SMALL", 1.5, "Podkarpacie")),
                new Scenario("MIASTO_Podlasie_Bialystok", "user_bia", "501000010", new PackageDispatchRequest(
                        "Paweł Mazur", "601000010", "bia@example.com", "HOME", "Lipowa 4", "15-001", "Białystok", null, null, "SMALL", 1.3, "Podlasie")),
                new Scenario("FALLBACK_Centralny", "user_cen", "501000009", new PackageDispatchRequest(
                        "Adam Szymański", "601000009", "cen@example.com", "HOME", "Leśna 8", "10-001", "NieznaneMiasto", null, null, "MEDIUM", 2.0, "Centralny")),
                new Scenario("MULTI_Krakow_1", "user_krk", "501000001", new PackageDispatchRequest(
                        "Odbiorca K1", "602000001", null, "HOME", "Karmelicka 1", "31-128", "Kraków", null, null, "SMALL", 1.0, "Multi Kraków #1")),
                new Scenario("MULTI_Krakow_2", "user_krk", "501000001", new PackageDispatchRequest(
                        "Odbiorca K2", "602000002", null, "LOCKER", null, null, null, "KRA22M", "Tarnów", "MEDIUM", 3.4, "Multi Małopolska #2"))
        ));
        Collections.shuffle(scenarios, RANDOM);
        return scenarios;
    }

    private static void registerScenarioUsers(
            UserRegistrationService registrationService,
            UserRepository userRepository,
            List<Scenario> scenarios
    ) {
        for (Scenario scenario : scenarios) {
            if (!userRepository.existsByLogin(scenario.senderLogin())) {
                registrationService.registerUser(
                        scenario.senderLogin(),
                        scenario.senderPhone(),
                        "haslo123",
                        "haslo123"
                );
            }
        }
    }

    private static List<Long> startScenariosConcurrently(
            PackageDispatchService dispatchService,
            List<Scenario> scenarios
    ) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(scenarios.size());
        try {
            List<Callable<Long>> tasks = new ArrayList<>();
            for (Scenario s : scenarios) {
                tasks.add(() -> dispatchService.startDeliveryProcess(s.senderLogin(), s.request()));
            }

            List<Future<Long>> futures = executor.invokeAll(tasks);
            List<Long> keys = new ArrayList<>();
            for (Future<Long> f : futures) {
                keys.add(f.get());
            }
            return keys;
        } finally {
            executor.shutdown();
        }
    }

    private static void monitorAndSimulateUntilCompletion(
            CamundaClient camundaClient,
            PackageRepository packageRepository,
            List<Long> instanceKeys,
            Duration timeout
    ) throws InterruptedException {
        Set<Long> trackedKeys = new HashSet<>(instanceKeys);
        Set<Long> handledTaskKeys = new HashSet<>();
        Map<Long, Boolean> lockerPickupDecisions = new HashMap<>();

        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            simulateOpenUserTasks(camundaClient, packageRepository, trackedKeys, handledTaskKeys, lockerPickupDecisions);

            List<PackageEntity> tracked = packageRepository.findByProcessInstanceKeyIn(instanceKeys);
            long finishedCount = tracked.stream()
                    .filter(p -> TERMINAL_STATUSES.contains(p.getStatus()))
                    .count();

            log.info("Postęp symulacji: {}/{} paczek osiągnęło stan końcowy.", finishedCount, instanceKeys.size());

            if (tracked.size() == instanceKeys.size() && finishedCount == instanceKeys.size()) {
                return;
            }
            Thread.sleep(1000);
        }
        log.warn("Osiągnięto limit czasu oczekiwania ({} s) dla części instancji.", timeout.toSeconds());
    }

    private static void simulateOpenUserTasks(
            CamundaClient camundaClient,
            PackageRepository packageRepository,
            Set<Long> trackedKeys,
            Set<Long> handledTaskKeys,
            Map<Long, Boolean> lockerPickupDecisions
    ) {
        final List<UserTask> openTasks;
        try {
            openTasks = camundaClient.newUserTaskSearchRequest()
                    .filter(f -> f.state(UserTaskState.CREATED))
                    .send()
                    .join()
                    .items();
        } catch (RuntimeException ex) {
            log.debug("Nie udało się pobrać listy aktywnych UserTasków: {}", ex.getMessage());
            return;
        }

        if (openTasks.isEmpty()) {
            return;
        }

        Map<Long, PackageEntity> packagesByInstanceKey = new HashMap<>();
        for (PackageEntity pkg : packageRepository.findByProcessInstanceKeyIn(new ArrayList<>(trackedKeys))) {
            packagesByInstanceKey.put(pkg.getProcessInstanceKey(), pkg);
        }

        for (UserTask task : openTasks) {
            Long instanceKey = task.getProcessInstanceKey();
            Long taskKey = task.getUserTaskKey();
            if (instanceKey == null || taskKey == null || !trackedKeys.contains(instanceKey) || handledTaskKeys.contains(taskKey)) {
                continue;
            }

            if ("UserTask_WprowadzenieKoduIOdebraniePaczki".equals(task.getElementId())) {
                // Losowo (20%) symulujemy brak odbioru ze skrytki, aby uruchomić BoundaryTimer i ścieżkę zwrotu
                boolean willPickUp = lockerPickupDecisions.computeIfAbsent(instanceKey, k -> RANDOM.nextInt(100) < 80);
                if (!willPickUp) {
                    handledTaskKeys.add(taskKey);
                    log.info("[Symulacja UserTask] Odbiorca nie odebrał paczki ze skrytki (inst. {}) — oczekiwanie na timeout zwrotu.",
                            instanceKey);
                    continue;
                }
            }

            Map<String, Object> variables = buildUserTaskVariables(task.getElementId(), packagesByInstanceKey.get(instanceKey));
            try {
                camundaClient.newCompleteUserTaskCommand(taskKey)
                        .variables(variables)
                        .send()
                        .join();
                handledTaskKeys.add(taskKey);
                log.info("[Symulacja UserTask] Zakończono '{}' (taskKey={}, instancja={}) ze zmiennymi {}.",
                        task.getElementId(), taskKey, instanceKey, variables);
            } catch (RuntimeException ex) {
                log.debug("Ponowienie zakończenia UserTask {} w kolejnym cyklu: {}", taskKey, ex.getMessage());
            }
        }
    }

    private static Map<String, Object> buildUserTaskVariables(String elementId, PackageEntity pkg) {
        if ("UserTask_PodanieKoduLubPodpisu".equals(elementId)) {
            return Map.of("confirmationMethod", RANDOM.nextBoolean() ? "PIN" : "PODPIS");
        }
        if ("UserTask_WprowadzenieKoduIOdebraniePaczki".equals(elementId)) {
            String code = pkg != null && pkg.getPickupCode() != null ? pkg.getPickupCode() : "000000";
            return Map.of("enteredCode", code);
        }
        return Map.of();
    }

    private static void printSummaryTable(PackageRepository packageRepository, List<Long> instanceKeys) {
        List<PackageEntity> packages = packageRepository.findByProcessInstanceKeyIn(instanceKeys);

        System.out.println("\n==================== PODSUMOWANIE SYMULACJI CAMUNDA 8 ====================");
        System.out.printf("%-4s | %-15s | %-10s | %-8s | %-18s | %-24s | %-25s%n",
                "ID", "InstanceKey", "Nadawca", "Wariant", "Region", "Kurier", "Status");
        System.out.println("--------------------------------------------------------------------------------------------------------------------");
        for (PackageEntity p : packages) {
            System.out.printf("%-4d | %-15s | %-10s | %-8s | %-18s | %-24s | %-25s%n",
                    p.getId(),
                    p.getProcessInstanceKey(),
                    p.getSenderLogin(),
                    p.getDeliveryType().getBpmnVariant(),
                    p.getRegion() != null ? p.getRegion() : "-",
                    p.getAssignedCourier() != null ? p.getAssignedCourier() : "-",
                    p.getStatus().getLabel());
        }
        System.out.println("====================================================================================================================\n");
    }
}
