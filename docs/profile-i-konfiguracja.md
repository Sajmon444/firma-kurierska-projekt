# Profile i konfiguracja

Aplikacja obsługuje dwa profile Spring: `dev` (domyślny) oraz `prod`. Wspólne ustawienia znajdują się w `src/main/resources/application.yaml`, a specyficzne dla środowiska w `application-dev.yaml` i `application-prod.yaml`.

## Porównanie profili `dev` i `prod`

| Cecha | Profil `dev` | Profil `prod` |
|---|---|---|
| Baza danych | H2 in-memory (`jdbc:h2:mem:courier_dev_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL`) | PostgreSQL (`${DB_URL}`) |
| `spring.jpa.hibernate.ddl-auto` | `create-drop` | `${DB_DDL_AUTO:validate}` |
| `spring.jpa.show-sql` | `true` | `false` |
| Konsola H2 (`/h2-console`) | włączona | wyłączona |
| Dane startowe (`DevDataInitializer`) | tworzy użytkownika `test` / `testtest` (tel. `123456789`) | wyłączone |
| `PackagePlacementService` | `DevPackagePlacementService` (symulacja 1–96h względem limitu 72h) | `ProdPackagePlacementService` (oczekiwanie na potwierdzenie przez API) |
| `CourierPickupService` | `DevCourierPickupService` (symulacja 1–60h względem końca następnego dnia) | `ProdCourierPickupService` (oczekiwanie na potwierdzenie przez API) |

## Nieblokujące oczekiwanie w profilu `prod`

W profilu `prod` workery fizycznych etapów (`umieszczenie_paczki_w_punkcie` i `odbior_paczki_z_punktu`) nie zatrzymują wątków w pętli:
1. Jeśli termin jeszcze nie minął, a potwierdzenie nie zostało zapisane, serwis rzuca `AwaitingConfirmationException`.
2. Worker (`PackagePlacementWorker` lub `CourierPickupWorker`) zamienia wyjątek na `CamundaError.jobError` z opóźnieniem ponowienia `5 min` (`AWAITING_BACKOFF`) i nie obniża liczby prób (`Math.max(1, job.getRetries())`).
3. Po wywołaniu odpowiedniego endpointu REST (`POST /api/doreczenie/paczki/{id}/umiesc` lub `POST /api/doreczenie/paczki/{id}/odbior-kuriera`) kolejne uruchomienie workera odczytuje zaktualizowany stan z bazy i kończy zadanie.
4. Jeśli termin minął, serwis ustawia `CANCELLED` albo `PICKUP_EXPIRED` i zwraca `false`, co uruchamia odpowiedni błąd BPMN (`PRZESYLKA_ANULOWANA` lub `BRAK_ODBIORU_W_TERMINIE`).

## Klucze konfiguracji i zmienne środowiskowe

### Wspólne (`application.yaml`)
| Właściwość | Wartość domyślna | Opis |
|---|---|---|
| `spring.profiles.active` | `dev` | Aktywny profil startowy |
| `server.port` | `8081` | Port serwera HTTP aplikacji |
| `camunda.client.mode` | `self-managed` | Tryb połączenia z Camunda 8 |
| `camunda.client.enabled` | `true` | Włączenie klienta Camunda |
| `camunda.client.rest-address` | `http://localhost:8080` | Adres REST API Camundy |
| `camunda.client.grpc-address` | `http://localhost:26500` | Adres gRPC Camundy |

### Parametry timerów BPMN (`PackageDispatchService`)
| Właściwość | Wartość domyślna | Zmienna procesu |
|---|---|---|
| `app.bpmn.retry-delay` | `PT24H` | `retryDelay` (oczekiwanie między próbami doręczenia `DOM`) |
| `app.bpmn.locker-pickup-timeout` | `PT48H` | `lockerPickupTimeout` (czas na odbiór ze skrytki `SKRYTKA`) |

### Zmienne środowiskowe profilu `prod` (`application-prod.yaml`)
| Zmienna | Wartość domyślna | Opis |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/courier_system` | Adres JDBC bazy PostgreSQL |
| `DB_USERNAME` | `admin` | Nazwa użytkownika bazy |
| `DB_PASSWORD` | puste | Hasło użytkownika bazy |
| `DB_DDL_AUTO` | `validate` | Tryb zarządzania schematem przez Hibernate |

## Czyszczenie instancji procesów (`clean-camunda.sh`)

Skrypt `clean-camunda.sh` usuwa instancje procesów z lokalnej Camundy 8.9 (wymaga zainstalowanych `curl` i `jq`):
1. Sprawdza połączenie pod `GET /v2/topology`.
2. Anuluje wszystkie aktywne instancje (`ACTIVE` -> `POST /v2/process-instances/{key}/cancellation`).
3. Zleca usunięcie historii zakończonych i przerwanych instancji (`COMPLETED`, `TERMINATED`) przez operację batch `POST /v2/process-instances/deletion` (lub pojedynczo, jeśli endpoint batch nie jest dostępny).

Opcjonalne zmienne środowiskowe skryptu: `CAMUNDA_URL` (domyślnie `http://localhost:8080`) oraz `CAMUNDA_TOKEN` (nagłówek `Authorization: Bearer`).
