# Cykl życia i model danych

Dokument opisuje stany przesyłki (`PackageStatus`), encje JPA, typy wyliczeniowe oraz mechanizmy pilnujące spójności danych w bazie.

## Diagram stanów `PackageStatus`

```mermaid
stateDiagram-v2
    [*] --> REGISTERED
    REGISTERED --> PAID : potwierdzenie parametrów i płatności
    PAID --> PLACED_IN_POINT : nadanie w ciągu 3 dni
    PAID --> CANCELLED : przekroczenie limitu 3 dni
    REGISTERED --> CANCELLED : przekroczenie limitu 3 dni (prod)
    PLACED_IN_POINT --> DISPATCHED : rejestracja nadania
    DISPATCHED --> PICKED_UP : odbiór w terminie
    DISPATCHED --> PICKUP_EXPIRED : przekroczenie terminu odbioru
    PICKED_UP --> IN_SORTING_CENTER : skanowanie i wyznaczenie trasy
    IN_SORTING_CENTER --> IN_WAREHOUSE : przyjęcie w magazynie
    IN_WAREHOUSE --> ASSIGNED_TO_COURIER : przypisanie kuriera
    ASSIGNED_TO_COURIER --> LOADED_IN_VEHICLE : załadunek do samochodu
    LOADED_IN_VEHICLE --> OUT_FOR_DELIVERY : wydanie do doręczenia
    OUT_FOR_DELIVERY --> DELIVERED : odbiór w wariancie DOM
    OUT_FOR_DELIVERY --> RETURNED : 2 nieudane próby (DOM)
    OUT_FOR_DELIVERY --> IN_LOCKER : umieszczenie w skrytce (SKRYTKA)
    IN_LOCKER --> DELIVERED : odbiór ze skrytki
    IN_LOCKER --> RETURNED : przekroczenie 48h bez odbioru
    CANCELLED --> [*]
    PICKUP_EXPIRED --> [*]
    DELIVERED --> [*]
    RETURNED --> [*]
```

## Zestawienie statusów

| Stała `PackageStatus` | Etykieta polska | Kiedy ustawiana |
|---|---|---|
| `REGISTERED` | Zarejestrowana | Zapis nowej paczki w `startDeliveryProcess` |
| `PAID` | Opłacona | `confirmParametersAndPayment` |
| `PLACED_IN_POINT` | Umieszczona w punkcie | `DevPackagePlacementService`, `ProdPackagePlacementService` lub `POST /api/doreczenie/paczki/{id}/umiesc` |
| `CANCELLED` | Anulowana | Przekroczenie limitu 3 dni na umieszczenie paczki w punkcie |
| `DISPATCHED` | Nadana | `ShipmentRegistrationService.registerShipment` |
| `PICKED_UP` | Odebrana przez kuriera | `DevCourierPickupService` lub `POST /api/doreczenie/paczki/{id}/odbior-kuriera` |
| `PICKUP_EXPIRED` | Nieodebrana w terminie | Przekroczenie końca następnego dnia od `placedAt` |
| `IN_SORTING_CENTER` | W sortowni | `RouteScanningService.scanAndAssignRoute` |
| `IN_WAREHOUSE` | Zarejestrowana w magazynie | `WarehouseUnloadingService.unloadAndRegisterInWarehouse` |
| `ASSIGNED_TO_COURIER` | Przypisana do kuriera | `RouteOptimizationService.optimizeAndAssignCourier` |
| `LOADED_IN_VEHICLE` | Załadowana do samochodu | `PackageLoadingService.loadPackageIntoVehicle` |
| `OUT_FOR_DELIVERY` | Wydana do doręczenia | `ReleaseStatusService.markAsOutForDelivery` |
| `IN_LOCKER` | Umieszczona w skrytce | `DeliveryCompletionService.placeInLockerAndSendCode` |
| `DELIVERED` | Doręczona | `DeliveryCompletionService.confirmDelivery` |
| `RETURNED` | Zwrócona | `DeliveryCompletionService.processReturn` |

## Encje JPA

### `PackageEntity` (tabela `packages`)
Encja posiada adnotację `@DynamicUpdate`, aby ograniczyć nadpisywanie niezmienionych kolumn przy równoległych aktualizacjach.

| Grupa | Pola | Uwagi |
|---|---|---|
| Identyfikacja i uczestnicy | `id`, `senderLogin`, `recipientName`, `recipientPhone`, `recipientEmail` | `recipientPhone` przechowywany po normalizacji (9 cyfr) |
| Adres i paczkomat | `deliveryType`, `street`, `postalCode`, `city`, `lockerCode`, `lockerCity` | Pola `street`/`postalCode`/`city` dla `HOME`; `lockerCode`/`lockerCity` dla `LOCKER` |
| Parametry paczki | `packageSize`, `weight`, `notes` | `weight` w kilogramach (`> 0`, `<= 1000`) |
| Powiązanie z procesem | `processInstanceKey` (`updatable = false`), `labelCode` (`unique = true`), `status` | `processInstanceKey` zapisywany osobnym zapytaniem `UPDATE` po starcie instancji |
| Logistyka | `region`, `route`, `assignedCourier`, `subArea`, `deliveryOrder` | Uzupełniane w sortowni i podczas optymalizacji tras |
| Doręczenie i czas | `pickupCode`, `deliveryAttempts`, `createdAt` (`updatable = false`), `placedAt` | `createdAt` ustawiane przez `Clock` lub w `@PrePersist` |

### `CourierEntity` (tabela `couriers`)
| Pole | Ograniczenia | Opis |
|---|---|---|
| `id` | PK | Identyfikator kuriera |
| `name` | `NOT NULL`, `UNIQUE` | Nazwa w formacie `Kurier-<REGION>-01..03` |
| `region` | `NOT NULL` | Nazwa regionu logistycznego |
| `maxCapacity` | `NOT NULL` | Maksymalna liczba aktywnych paczek (domyślnie `100`) |
| `currentLoad` | `NOT NULL` | Bieżące obciążenie kuriera |

### `User` (tabela `users`)
| Pole | Ograniczenia | Opis |
|---|---|---|
| `id` | PK | Identyfikator użytkownika |
| `login` | `NOT NULL`, `UNIQUE` | Login (minimum 3 znaki) |
| `phone` | `NOT NULL`, `UNIQUE` | Znormalizowany 9-cyfrowy numer telefonu |
| `password` | `NOT NULL` | Skrót hasła (BCrypt) |

## Typy wyliczeniowe

- **`DeliveryType`**: `HOME` (wariant BPMN: `DOM`), `LOCKER` (wariant BPMN: `SKRYTKA`). Metoda `fromString` przyjmuje nazwy angielskie i polskie niezależnie od wielkości liter.
- **`PackageSize`**: `SMALL`, `MEDIUM`, `LARGE`. Metoda `fromString` przyjmuje pełne nazwy oraz skróty `S`, `M`, `L`.

## Mechanizmy spójności danych

- **Kompensacja startu procesu**: jeśli `camundaClient.newCreateInstanceCommand()` zakończy się błędem, `PackageDispatchService.startDeliveryProcess` usuwa wcześniej zapisany rekord z tabeli `packages`.
- **Blokada pesymistyczna**: `CourierRepository.findAvailableByRegionForUpdate` używa `LockModeType.PESSIMISTIC_WRITE`, aby dwa równoległe wątki nie przypisały paczek ponad limit `maxCapacity`.
- **Zwalnianie obciążenia kuriera**: `DeliveryCompletionService.confirmDelivery` i `processReturn` wywołują `CourierRepository.decrementLoadByName`, które zmniejsza `currentLoad` o 1, nie schodząc poniżej `0`.
- **Idempotentność workerów**: serwisy sprawdzają stan początkowy lub już zapisane pola (`labelCode`, `region`/`route`, `assignedCourier`/`deliveryOrder`, `pickupCode`, `status`), dzięki czemu ponowienie zadania Camundy nie nadpisuje wcześniej utrwalonego wyniku.
