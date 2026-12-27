# Proces doręczenia (`doreczenie_przesylki`)

Definicja procesu znajduje się w pliku `src/main/resources/bpmn/doreczenie.bpmn`. Przy starcie aplikacji klasa `FirmaKurierskaProjektApplication` wdraża ją w silniku Camunda 8 za pomocą adnotacji `@Deployment(resources = "classpath:bpmn/doreczenie.bpmn")`.

## Diagram przepływu

```mermaid
flowchart TD
    Start(["Start: Rejestracja przesyłki"]) --> Pay["wprowadzenie_parametrow_i_oplacenie"]
    Pay -- "błąd: NIEPOPRAWNE_PARAMETRY" --> EndCancel(["Koniec: przesylka anulowana"])
    Pay --> Label["generowanie_etykiety"]
    Label --> Place["umieszczenie_paczki_w_punkcie"]
    Place -- "błąd: PRZESYLKA_ANULOWANA (limit 72h)" --> EndCancel
    Place --> Reg["rejestracja_nadania"]
    Reg --> Pickup["odbior_paczki_z_punktu"]
    Pickup -- "błąd: BRAK_ODBIORU_W_TERMINIE" --> EndCancel
    Pickup --> Scan["skanowanie_i_wyznaczanie_trasy"]
    Scan --> Unload["rozladunek_i_magazyn"]
    Unload --> Opt["optymalizacja_tras_i_przypisanie"]
    Opt --> Load["zaladunek_paczki"]
    Load --> Release["zmiana_statusu_wydana"]
    Release --> Variant{"wariant?"}

    Variant -- "DOM" --> Attempt["proba_doreczenia_przez_kuriera"]
    Attempt --> Present{"obecny = true?"}
    Present -- "tak" --> Sign["UserTask: Podanie kodu PIN lub podpisu"]
    Present -- "nie" --> Retry{"ponowic = true?"}
    Retry -- "tak" --> Wait24["Timer: retryDelay (domyślnie PT24H)"]
    Wait24 --> Attempt
    Retry -- "nie" --> Return["procedura_zwrotu"]

    Variant -- "SKRYTKA" --> ManualLocker["ManualTask: Dostarczenie do skrytki"]
    ManualLocker --> Code["wyslanie_kodu_do_odbiorcy"]
    Code --> PickupLocker["UserTask: Wprowadzenie kodu i odbiór"]
    PickupLocker -- "timer: lockerPickupTimeout (PT48H)" --> Return

    Sign --> Confirm["wyslanie_potwierdzenia_doreczenia"]
    PickupLocker --> Confirm
    Confirm --> EndOk(["Koniec: odebranie paczki"])
    Return --> EndReturn(["Koniec: paczka niedostarczona (zwrot)"])
```

## Tory odpowiedzialności (*lanes*)

| Tor | Elementy procesu |
|---|---|
| `Nadawca` | `StartEvent_RejestracjaPrzesylki`, `ServiceTask_UmieszczeniePaczkiWPunkcie`, `BoundaryError_PrzesylkaAnulowana` |
| `System informatyczny` | `ServiceTask_WprowadzenieParametrowIOplacenie`, `BoundaryError_NiepoprawneParametry`, `ServiceTask_GenerowanieEtykiety`, `ServiceTask_RejestracjaNadania`, `ServiceTask_SkanowanieIWyznaczanieTrasy`, `ServiceTask_OptymalizacjaTrasIPrzypisanie`, `ServiceTask_ZmianaStatusuWydana`, `Gateway_WeryfikacjaWariantuDoreczenia`, `ServiceTask_WyslanieKoduDoOdbiorcy`, `EndEvent_PrzesylkaAnulowana` |
| `Kurier` | `ServiceTask_OdbiorPaczkiZPunktu`, `BoundaryError_BrakOdbioru`, `ServiceTask_ZaladunekPaczki`, `ServiceTask_ProbaDoreczeniaPrzezKuriera`, `Gateway_CzyOdbiorcaObecny`, `Gateway_CzyPonowicProbe`, `TimerEvent_Odczekanie24h`, `ManualTask_DostarczenieDoSkrytki`, `ServiceTask_ProceduraZwrotu`, `EndEvent_PaczkaNiedostarczonaZwrot` |
| `Magazyn` | `ServiceTask_RozladunekIMagazyn` |
| `Odbiorca` | `UserTask_PodanieKoduLubPodpisu`, `UserTask_WprowadzenieKoduIOdebraniePaczki`, `BoundaryTimer_48h`, `ServiceTask_WyslaniePotwierdzeniaDoreczenia`, `EndEvent_OdebraniePaczki` |

## Przebieg krok po kroku

### 1. Rejestracja zgłoszenia i start procesu
Żądanie z formularza trafia do `PackageDispatchController.dispatchPackage` (`POST /doreczenie/nadaj`), który wywołuje `PackageDispatchService.startDeliveryProcess`.
1. Metoda waliduje login nadawcy, dane odbiorcy, numer telefonu (normalizacja do 9 cyfr), sposób doręczenia (`HOME` / `LOCKER`), gabaryt (`SMALL` / `MEDIUM` / `LARGE`), wagę (`> 0` i `<= 1000 kg`) oraz pola adresowe wymagane dla wybranego wariantu.
2. Zapisuje encję `PackageEntity` w bazie ze statusem `REGISTERED` i czasem `createdAt`.
3. Tworzy instancję procesu `doreczenie_przesylki` ze zmiennymi: `packageId`, `senderLogin`, `deliveryType`, `retryDelay`, `lockerPickupTimeout`.
4. Jeśli start procesu w Camundzie zgłosi wyjątek `RuntimeException`, rekord paczki jest usuwany (`deleteById`), aby nie pozostał bez powiązanego procesu.
5. Po udanym starcie zapisuje `processInstanceKey` przez `PackageRepository.updateProcessInstanceKey`.

### 2. Wprowadzenie parametrów i opłacenie
Worker `PackageParametersAndPaymentWorker` (`wprowadzenie_parametrow_i_oplacenie`) wywołuje `PackageDispatchService.confirmParametersAndPayment`.
- Jeśli `weight <= 0` lub `deliveryType == null`, worker rzuca błąd BPMN `NIEPOPRAWNE_PARAMETRY`, który kończy proces na `EndEvent_PrzesylkaAnulowana`.
- Dla paczki w statusie `REGISTERED` ustawia status `PAID`. Dla innych statusów nic nie zmienia (idempotentność).
- Zwraca zmienną `paid: true`.

### 3. Generowanie etykiety przewozowej
Worker `LabelGenerationWorker` (`generowanie_etykiety`) wywołuje `LabelGenerationService.generateShippingLabel`.
- Jeśli paczka ma już `labelCode`, zwraca go bez zmian.
- W przeciwnym razie losuje 12-cyfrowy numer (`100_000_000_000`–`999_999_999_999`), sprawdza unikalność (`existsByLabelCode`) i zapisuje przy pomocy `saveAndFlush`. W razie kolizji ponawia próbę maksymalnie 5 razy.
- Zwraca zmienną `labelCode`.

### 4. Umieszczenie paczki w punkcie nadania
Worker `PackagePlacementWorker` (`umieszczenie_paczki_w_punkcie`) korzysta z interfejsu `PackagePlacementService` z dwiema implementacjami zależnymi od profilu:
- **`dev` (`DevPackagePlacementService`)**: losuje czas od 1 do 96 godzin. Do 72 godzin ustawia status `PLACED_IN_POINT` oraz `placedAt`; powyżej 72 godzin ustawia `CANCELLED` i zwraca `false`.
- **`prod` (`ProdPackagePlacementService`)**: nie blokuje wątku. Jeśli `placedAt` nie jest ustawione i nie minęły 3 dni od `createdAt`, rzuca `AwaitingConfirmationException`. Worker zgłasza wtedy `jobError` z opóźnieniem `5 min` (`AWAITING_BACKOFF`) bez zmniejszania liczby prób. Gdy nadawca potwierdzi nadanie przez `POST /api/doreczenie/paczki/{id}/umiesc`, kolejne uruchomienie zalicza krok.

Zwrot `false` powoduje zgłoszenie błędu BPMN `PRZESYLKA_ANULOWANA` i zakończenie procesu w `EndEvent_PrzesylkaAnulowana`.

### 5. Rejestracja nadania
Worker `ShipmentRegistrationWorker` (`rejestracja_nadania`) wywołuje `ShipmentRegistrationService.registerShipment`.
- Dla paczki ze statusem `CANCELLED` rzuca `IllegalStateException` (kończąc zadanie bez ponowień).
- Dla pozostałych (jeśli nie ma jeszcze `DISPATCHED`) ustawia status `DISPATCHED`.
- Zwraca `registered: true`.

### 6. Odbiór paczki z punktu i transport do sortowni
Worker `CourierPickupWorker` (`odbior_paczki_z_punktu`) korzysta z `CourierPickupService`. Graniczny termin odbioru to koniec następnego dnia kalendarzowego po `placedAt` (wyliczany w `calculatePickupDeadline`).
- **`dev` (`DevCourierPickupService`)**: losuje opóźnienie 1–60 godzin. Jeśli nie przekracza terminu, ustawia `PICKED_UP`; w przeciwnym razie `PICKUP_EXPIRED` i zwraca `false`.
- **`prod` (`ProdCourierPickupService`)**: sprawdza bieżący czas względem terminu. Przed terminem bez potwierdzenia rzuca `AwaitingConfirmationException` (ponowienie co `5 min`). Potwierdzenie następuje przez `POST /api/doreczenie/paczki/{id}/odbior-kuriera`.

Zwrot `false` powoduje zgłoszenie błędu BPMN `BRAK_ODBIORU_W_TERMINIE` i zakończenie procesu w `EndEvent_PrzesylkaAnulowana`.

### 7. Skanowanie i wyznaczanie trasy
Worker `RouteScanningWorker` (`skanowanie_i_wyznaczanie_trasy`) wywołuje `RouteScanningService.scanAndAssignRoute`.
- Dla dostawy `LOCKER` bierze miejscowość `lockerCity`, dla `HOME` — `city`.
- Najpierw dopasowuje miasto w mapie `CITY_TO_REGION` (po normalizacji ASCII), następnie prefiks kodu pocztowego (`00`–`99`), a w braku dopasowania przypisuje hub `Centralny` (`HUB-STR`).
- Buduje kod trasy w formacie `<HUB> -> <KOD_MIASTA>-<01..15>`, ustawia status `IN_SORTING_CENTER` i zwraca `region` oraz `route`.

### 8. Rozładunek i rejestracja w magazynie
Worker `WarehouseUnloadingWorker` (`rozladunek_i_magazyn`) wywołuje `WarehouseUnloadingService.unloadAndRegisterInWarehouse`, ustawiając status `IN_WAREHOUSE`. Zwraca `inWarehouse: true`.

### 9. Optymalizacja tras i przypisanie do kuriera
Worker `RouteOptimizationWorker` (`optymalizacja_tras_i_przypisanie`) wywołuje `RouteOptimizationService.optimizeAndAssignCourier`.
- Jeśli region nie ma jeszcze kurierów w tabeli `couriers`, tworzy 3 rekordy (`Kurier-<REGION>-01`..`03`, gdzie pierwszy startuje z pełnym obciążeniem `100/100`).
- Pobiera wolnych kurierów z regionu z blokadą pesymistyczną (`LockModeType.PESSIMISTIC_WRITE`), wybiera jednego losowo, zwiększa jego `currentLoad` o 1 i ustawia na paczce `assignedCourier`, `subArea` oraz status `ASSIGNED_TO_COURIER`.
- Przelicza `deliveryOrder` dla wszystkich aktywnych paczek tego kuriera posortowanych po `subArea` i `id`.
- Jeśli brakuje wolnych kurierów (`IllegalStateException`), worker planuje ponowienie zadania z opóźnieniem `2 min` (`CAPACITY_RETRY_BACKOFF`).
- Zwraca `courier`, `subArea`, `deliveryOrder`.

### 10. Załadunek paczki do samochodu
Worker `PackageLoadingWorker` (`zaladunek_paczki`) wywołuje `PackageLoadingService.loadPackageIntoVehicle`, ustawiając status `LOADED_IN_VEHICLE`. Zwraca `loaded: true`.

### 11. Zmiana statusu na wydaną do doręczenia
Worker `ReleaseStatusWorker` (`zmiana_statusu_wydana`) wywołuje `ReleaseStatusService.markAsOutForDelivery`, ustawia status `OUT_FOR_DELIVERY` i zwraca `status` oraz `wariant` (`DOM` lub `SKRYTKA`). Na bramce `Gateway_WeryfikacjaWariantuDoreczenia` proces rozgałęzia się (domyślny przepływ to `SKRYTKA`).

### 12. Wariant `DOM` — próby doręczenia pod adres
1. Worker `DeliveryCompletionWorkers.handleDeliveryAttempt` (`proba_doreczenia_przez_kuriera`) wywołuje `DeliveryCompletionService.attemptHomeDelivery`.
2. Zwiększa `deliveryAttempts` i sprawdza obecność odbiorcy (domyślnie losowo, 75% szans na `true`).
3. Jeśli `obecny = true`, proces przechodzi do `UserTask_PodanieKoduLubPodpisu`.
4. Jeśli `obecny = false` i `attemptCount < 2` (`MAX_HOME_DELIVERY_ATTEMPTS`), ustawia `ponowic = true`, proces czeka na timerze `TimerEvent_Odczekanie24h` (`retryDelay`, domyślnie `PT24H`) i ponawia próbę.
5. Po wyczerpaniu 2 prób (`ponowic = false`) proces przechodzi do procedury zwrotu.

### 13. Wariant `SKRYTKA` — dostawa do paczkomatu
1. `ManualTask_DostarczenieDoSkrytki` oznacza fizyczne włożenie paczki do skrytki.
2. Worker `DeliveryCompletionWorkers.handleSendLockerCode` (`wyslanie_kodu_do_odbiorcy`) wywołuje `DeliveryCompletionService.placeInLockerAndSendCode`: losuje 6-cyfrowy kod odbioru (`pickupCode`), ustawia status `IN_LOCKER` i zwraca `pickupCode` oraz `status`.
3. `UserTask_WprowadzenieKoduIOdebraniePaczki` czeka na odbiór przez odbiorcę.
4. Timer graniczny `BoundaryTimer_48h` (`lockerPickupTimeout`, domyślnie `PT48H`) przerywa oczekiwanie po upływie czasu i kieruje proces do procedury zwrotu.

### 14. Zakończenie procesu
- **Doręczenie**: po zakończeniu dowolnego z dwóch zadań użytkownika (`UserTask_PodanieKoduLubPodpisu` lub `UserTask_WprowadzenieKoduIOdebraniePaczki`) worker `wyslanie_potwierdzenia_doreczenia` ustawia status `DELIVERED`, zmniejsza `currentLoad` przypisanego kuriera (minimum 0) i kończy proces w `EndEvent_OdebraniePaczki`.
- **Zwrot**: worker `procedura_zwrotu` ustawia status `RETURNED`, zmniejsza `currentLoad` przypisanego kuriera i kończy proces w `EndEvent_PaczkaNiedostarczonaZwrot`.

## Zestawienie workerów Camundy

Wszystkie workery w definicji BPMN mają `retries="3"`, `timeout = 30_000L` (30 s) i `retryBackoff = 5_000L` (5 s) na poziomie adnotacji `@JobWorker`.

| Typ zadania (`type`) | Klasa workera | Zmienne wyjściowe | Błąd BPMN / specjalne ponowienie |
|---|---|---|---|
| `wprowadzenie_parametrow_i_oplacenie` | `PackageParametersAndPaymentWorker` | `paid` | `NIEPOPRAWNE_PARAMETRY` |
| `generowanie_etykiety` | `LabelGenerationWorker` | `labelCode` | `retries=0` dla `IllegalArgumentException` |
| `umieszczenie_paczki_w_punkcie` | `PackagePlacementWorker` | `placed` | `PRZESYLKA_ANULOWANA`; backoff `5 min` dla `AwaitingConfirmationException` |
| `rejestracja_nadania` | `ShipmentRegistrationWorker` | `registered` | `retries=0` dla `IllegalArgumentException` / `IllegalStateException` |
| `odbior_paczki_z_punktu` | `CourierPickupWorker` | `pickedUp` | `BRAK_ODBIORU_W_TERMINIE`; backoff `5 min` dla `AwaitingConfirmationException` |
| `skanowanie_i_wyznaczanie_trasy` | `RouteScanningWorker` | `region`, `route` | `retries=0` dla `IllegalArgumentException` |
| `rozladunek_i_magazyn` | `WarehouseUnloadingWorker` | `inWarehouse` | `retries=0` dla `IllegalArgumentException` |
| `optymalizacja_tras_i_przypisanie` | `RouteOptimizationWorker` | `courier`, `subArea`, `deliveryOrder` | backoff `2 min` dla `IllegalStateException` (brak wolnych kurierów) |
| `zaladunek_paczki` | `PackageLoadingWorker` | `loaded` | `retries=0` dla `IllegalArgumentException` |
| `zmiana_statusu_wydana` | `ReleaseStatusWorker` | `status`, `wariant` | `retries=0` dla `IllegalArgumentException` |
| `proba_doreczenia_przez_kuriera` | `DeliveryCompletionWorkers` | `obecny`, `ponowic`, `attemptCount` | `retries=0` dla `IllegalArgumentException` |
| `wyslanie_kodu_do_odbiorcy` | `DeliveryCompletionWorkers` | `pickupCode`, `status` | `retries=0` dla `IllegalArgumentException` |
| `wyslanie_potwierdzenia_doreczenia` | `DeliveryCompletionWorkers` | `delivered`, `status` | `retries=0` dla `IllegalArgumentException` |
| `procedura_zwrotu` | `DeliveryCompletionWorkers` | `returned`, `status` | `retries=0` dla `IllegalArgumentException` |

## Timery i błędy BPMN

| Element | Zmienna / kod | Wartość domyślna | Skutek |
|---|---|---|---|
| `BoundaryError_NiepoprawneParametry` | `NIEPOPRAWNE_PARAMETRY` | — | Zakończenie w `EndEvent_PrzesylkaAnulowana` |
| `BoundaryError_PrzesylkaAnulowana` | `PRZESYLKA_ANULOWANA` | — | Zakończenie w `EndEvent_PrzesylkaAnulowana` |
| `BoundaryError_BrakOdbioru` | `BRAK_ODBIORU_W_TERMINIE` | — | Zakończenie w `EndEvent_PrzesylkaAnulowana` |
| `TimerEvent_Odczekanie24h` | `retryDelay` | `PT24H` | Ponowna próba doręczenia w wariancie `DOM` |
| `BoundaryTimer_48h` | `lockerPickupTimeout` | `PT48H` | Przekierowanie do `ServiceTask_ProceduraZwrotu` |
