# Testy

Testy w `src/test/java` są podzielone za pomocą adnotacji JUnit `@Tag` na trzy grupy: `common`, `dev` oraz `prod`.

## Uruchamianie testów (`run-all-tests.sh`)

Skrypt `run-all-tests.sh` uruchamia Mavena z flagami `-o -Daether.syncContext.named.factory=noop` i filtruje testy po tagu `-Dgroups`:

```bash
./run-all-tests.sh           # wszystkie grupy po kolei: common -> dev -> prod
./run-all-tests.sh --common  # tylko @Tag("common")
./run-all-tests.sh --dev     # tylko @Tag("dev")
./run-all-tests.sh --prod    # tylko @Tag("prod")
```

## Podział klas testowych

### Grupa `common` (niezależne od profilu)
- `BpmnProcessDefinitionTest` — weryfikacja struktury i poprawności definicji `doreczenie.bpmn`.
- `CamundaWorkersTest` — testy jednostkowe workerów Camundy (mapowanie zmiennych, błędy BPMN, polityka ponowień).
- `PackageDispatchServiceTest` — walidacja, start procesu, kompensacja przy błędzie Camundy, potwierdzenie nadania i odbioru.
- `LabelGenerationServiceTest` — generowanie unikalnych kodów etykiet i obsługa kolizji.
- `ShipmentRegistrationServiceTest` — rejestracja nadania i odrzucenie anulowanych paczek.
- `RouteScanningServiceTest` — rozpoznawanie regionu po mieście i kodzie pocztowym, normalizacja ASCII.
- `WarehouseUnloadingServiceTest` — przyjęcie paczki w magazynie.
- `RouteOptimizationServiceTest` — przypisywanie kuriera i przeliczanie kolejności doręczeń.
- `PackageLoadingServiceTest` — zmiana statusu na załadowaną do pojazdu.
- `ReleaseStatusServiceTest` — wydanie do doręczenia i zwracany wariant BPMN.
- `DeliveryCompletionServiceTest` — próby doręczenia `DOM`, generowanie kodu skrytki, potwierdzenie doręczenia i zwrot ze zwolnieniem obciążenia.
- `RepositoriesIntegrationTest` — testy zapytań JPA (`PackageRepository`, `CourierRepository`, `UserRepository`).
- `UserLoginServiceTest` — uwierzytelnianie użytkownika i obsługa błędnych danych.
- `UserRegistrationServiceTest` — walidacja rejestracji, normalizacja numeru telefonu i sprawdzanie duplikatów.

### Grupa `dev` (profil deweloperski)
- `FirmaKurierskaProjektApplicationTests` — uruchomienie kontekstu Spring Boot w profilu `dev`.
- `DevPackagePlacementServiceTest` — symulacja umieszczenia paczki w punkcie nadania i przekroczenia limitu 72h.
- `DevCourierPickupServiceTest` — symulacja odbioru paczki przez kuriera i wygaśnięcia terminu.
- `WebControllersIntegrationTest` — testy integracyjne kontrolerów HTML i REST API wraz z CSRF i sesją HTTP.
- `DeliveryProcessEndToEndTest` — pełny przepływ procesu doręczenia w profilu `dev`.

### Grupa `prod` (profil produkcyjny)
- `ProdServicesTest` — testy `ProdPackagePlacementService` i `ProdCourierPickupService` (w tym zgłaszanie `AwaitingConfirmationException` i wygaśnięcie terminu).
- `ProdProfileEndToEndTest` — przepływ procesu doręczenia w profilu `prod`.

## Pliki pomocnicze w `src/test/java`
- `CamundaTestStubs` — atrapy odpowiedzi klienta Camundy używane w testach.
- `CamundaLiveScenarioRunner` — klasa pomocnicza do uruchamiania scenariuszy przeciwko działającej lokalnej instancji Camundy 8.
