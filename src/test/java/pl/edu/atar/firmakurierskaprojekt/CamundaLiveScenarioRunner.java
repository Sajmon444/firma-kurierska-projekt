package pl.edu.atar.firmakurierskaprojekt;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageEntity;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.jpa.PackageRepository;
import pl.edu.atar.firmakurierskaprojekt.doreczenie.nadaniepaczki.service.PackageDispatchService;
import pl.edu.atar.firmakurierskaprojekt.userregistration.jpa.UserRepository;
import pl.edu.atar.firmakurierskaprojekt.userregistration.service.UserRegistrationService;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Samodzielny runner do testowania na żywo z uruchomionym silnikiem Camunda 8 (Self-Managed).
 * <p>
 * Uruchamia pełną aplikację Spring Boot (z włączonym klientem Camundy, deploymentem {@code doreczenie.bpmn}
 * oraz wszystkimi workerami {@code @JobWorker}), tworzy wielu równoległych użytkowników i uruchamia
 * jednocześnie wiele instancji procesu dla różnych scenariuszy i ścieżek BPMN, umożliwiając
 * bieżącą obserwację wykonania w panelu Camunda Operate ({@code http://localhost:8080}).
 */
@Slf4j
public class CamundaLiveScenarioRunner {

    private static final Set<String> TERMINAL_STATUSES = Set.of(
            "Wydana do doręczenia",
            "Anulowana",
            "Nieodebrana w terminie"
    );

    private record Scenario(
            String name,
            String senderLogin,
            String senderPhone,
            String recipientName,
            String recipientPhone,
            String deliveryType,
            String street,
            String postalCode,
            String city,
            String lockerCode,
            String lockerCity,
            String packageSize,
            double weight,
            String notes
    ) {
    }

    public static void main(String[] args) throws Exception {
        log.info("Uruchamianie aplikacji oraz symulatora wielu użytkowników dla Camunda 8...");
        ConfigurableApplicationContext context = SpringApplication.run(FirmaKurierskaProjektApplication.class, args);

        UserRegistrationService registrationService = context.getBean(UserRegistrationService.class);
        UserRepository userRepository = context.getBean(UserRepository.class);
        PackageDispatchService dispatchService = context.getBean(PackageDispatchService.class);
        PackageRepository packageRepository = context.getBean(PackageRepository.class);

        List<Scenario> scenarios = buildAllScenarios();
        registerScenarioUsers(registrationService, userRepository, scenarios);

        log.info("Startowanie {} równoległych procesów doręczenia w Camunda 8...", scenarios.size());
        List<Long> instanceKeys = startScenariosConcurrently(dispatchService, scenarios);

        log.info("Uruchomiono {} instancji procesów: {}", instanceKeys.size(), instanceKeys);
        log.info("Możesz teraz obserwować instancje na żywo w Camunda Operate (http://localhost:8080).");

        monitorUntilCompletion(packageRepository, instanceKeys, Duration.ofSeconds(90));

        printSummaryTable(packageRepository, instanceKeys);

        log.info("Symulacja zakończona. Naciśnij ENTER w konsoli, aby zatrzymać aplikację (lub Ctrl+C).");
        System.in.read();
        SpringApplication.exit(context, () -> 0);
    }

    private static List<Scenario> buildAllScenarios() {
        return List.of(
                // 1. Wariant DOM - różne regiony po nazwie miasta
                new Scenario("DOM_Krakow_Malopolska", "user_krk", "501000001", "Jan Kowalski", "601000001",
                        "HOME", "Floriańska 10", "31-021", "Kraków", null, null, "M", 2.5, "Scenariusz DOM Kraków"),
                new Scenario("DOM_Wroclaw_DolnySlask", "user_wro", "501000002", "Anna Nowak", "601000002",
                        "HOME", "Świdnicka 5", "50-066", "Wrocław", null, null, "L", 7.2, "Scenariusz DOM Wrocław"),
                new Scenario("DOM_Gdansk_Pomorze", "user_gda", "501000003", "Piotr Wiśniewski", "601000003",
                        "HOME", "Długa 12", "80-827", "Gdańsk", null, null, "S", 0.9, "Scenariusz DOM Gdańsk"),
                new Scenario("DOM_Lodz_PolskieZnaki", "user_lod", "501000004", "Ewa Zielińska", "601000004",
                        "HOME", "Piotrkowska 44", "90-001", "Łódź", null, null, "M", 3.1, "Scenariusz DOM Łódź"),

                // 2. Wariant SKRYTKA (LOCKER) - różne regiony
                new Scenario("SKRYTKA_Warszawa_Mazowsze", "user_waw", "501000005", "Marek Wójcik", "601000005",
                        "LOCKER", null, null, null, "WAW01M", "Warszawa", "S", 1.1, "Scenariusz SKRYTKA Warszawa"),
                new Scenario("SKRYTKA_Poznan_Wielkopolska", "user_poz", "501000006", "Kasia Kamińska", "601000006",
                        "LOCKER", null, null, null, "POZ15A", "Poznań", "M", 4.0, "Scenariusz SKRYTKA Poznań"),
                new Scenario("SKRYTKA_Katowice_Slask", "user_kat", "501000007", "Tomek Lewandowski", "601000007",
                        "LOCKER", null, null, null, "KAT08B", "Katowice", "L", 9.5, "Scenariusz SKRYTKA Katowice"),

                // 3. Rozpoznawanie regionu po kodzie pocztowym i fallback Centralny
                new Scenario("KOD_Podkarpacie_35", "user_rze", "501000008", "Ola Dąbrowska", "601000008",
                        "HOME", "Polna 3", "35-100", "MałaWieś", null, null, "S", 1.5, "Fallback po kodzie 35-xxx"),
                new Scenario("FALLBACK_Centralny", "user_cen", "501000009", "Adam Szymański", "601000009",
                        "HOME", "Leśna 8", "10-001", "NieznaneMiasto", null, null, "M", 2.0, "Fallback Centralny HUB-STR"),

                // 4. Równoległe paczki do tego samego regionu (weryfikacja obciążenia kurierów i kolejności)
                new Scenario("MULTI_Krakow_1", "user_krk", "501000001", "Odbiorca K1", "602000001",
                        "HOME", "Karmelicka 1", "31-128", "Kraków", null, null, "S", 1.0, "Multi Kraków #1"),
                new Scenario("MULTI_Krakow_2", "user_krk", "501000001", "Odbiorca K2", "602000002",
                        "HOME", "Grodzka 15", "31-006", "Kraków", null, null, "M", 2.2, "Multi Kraków #2"),
                new Scenario("MULTI_Krakow_3", "user_krk", "501000001", "Odbiorca K3", "602000003",
                        "LOCKER", null, null, null, "KRA22M", "Tarnów", "M", 3.4, "Multi Małopolska #3")
        );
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
            for (int i = 0; i < scenarios.size(); i++) {
                final Scenario s = scenarios.get(i);
                final int index = i;
                tasks.add(() -> {
                    // Minimalne przesunięcie czasowe, aby bezpiecznie zainicjować pulę kurierów w nowym regionie
                    Thread.sleep(index * 150L);
                    long key = dispatchService.startDeliveryProcess(
                            s.senderLogin(),
                            s.recipientName(),
                            s.recipientPhone(),
                            s.senderLogin() + "@example.com",
                            s.deliveryType(),
                            s.street(),
                            s.postalCode(),
                            s.city(),
                            s.lockerCode(),
                            s.lockerCity(),
                            s.packageSize(),
                            s.weight(),
                            s.notes()
                    );
                    log.info("[{}] Wystartowano proces dla użytkownika '{}' -> instanceKey={}",
                            s.name(), s.senderLogin(), key);
                    return key;
                });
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

    private static void monitorUntilCompletion(
            PackageRepository packageRepository,
            List<Long> instanceKeys,
            Duration timeout
    ) throws InterruptedException {
        Instant deadline = Instant.now().plus(timeout);
        while (Instant.now().isBefore(deadline)) {
            List<PackageEntity> tracked = packageRepository.findAll().stream()
                    .filter(p -> p.getProcessInstanceKey() != null && instanceKeys.contains(p.getProcessInstanceKey()))
                    .toList();

            long finishedCount = tracked.stream()
                    .filter(p -> TERMINAL_STATUSES.contains(p.getStatus()))
                    .count();

            log.info("Postęp symulacji: {}/{} paczek osiągnęło stan końcowy zaimplementowanej części procesu.",
                    finishedCount, instanceKeys.size());

            if (tracked.size() == instanceKeys.size() && finishedCount == instanceKeys.size()) {
                return;
            }
            Thread.sleep(1000);
        }
        log.warn("Osiągnięto limit czasu oczekiwania ({} s). Część instancji może nadal oczekiwać w Camundzie.",
                timeout.toSeconds());
    }

    private static void printSummaryTable(PackageRepository packageRepository, List<Long> instanceKeys) {
        List<PackageEntity> packages = packageRepository.findAll().stream()
                .filter(p -> p.getProcessInstanceKey() != null && instanceKeys.contains(p.getProcessInstanceKey()))
                .toList();

        System.out.println("\n==================== PODSUMOWANIE SYMULACJI CAMUNDA 8 ====================");
        System.out.printf("%-4s | %-15s | %-10s | %-8s | %-15s | %-16s | %-25s%n",
                "ID", "InstanceKey", "Nadawca", "Wariant", "Region", "Kurier", "Status końcowy");
        System.out.println("----------------------------------------------------------------------------------------------------------");
        for (PackageEntity p : packages) {
            String wariant = "HOME".equalsIgnoreCase(p.getDeliveryType()) ? "DOM" : "SKRYTKA";
            System.out.printf("%-4d | %-15s | %-10s | %-8s | %-15s | %-16s | %-25s%n",
                    p.getId(),
                    p.getProcessInstanceKey(),
                    p.getSenderLogin(),
                    wariant,
                    p.getRegion() != null ? p.getRegion() : "-",
                    p.getAssignedCourier() != null ? p.getAssignedCourier() : "-",
                    p.getStatus());
        }
        System.out.println("==========================================================================================================\n");
    }
}
