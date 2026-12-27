# Firma Kurierska – Spring Boot + Camunda 8

Aplikacja webowa obsługująca rejestrację i logowanie użytkowników, nadawanie przesyłek (dostawa pod adres `HOME` oraz do skrytki `LOCKER`) oraz wykonanie procesu logistycznego `doreczenie_przesylki` w silniku **Camunda 8 (Self-Managed)**.

## Wymagania
- **Java 25**
- **Camunda 8.9 Self-Managed** (REST: `http://localhost:8080`, gRPC: `http://localhost:26500`)
- **PostgreSQL** (wyłącznie dla profilu `prod`; profil `dev` korzysta z wbudowanej bazy H2 in-memory)

## Profile uruchomieniowe
- `dev` *(domyślny)* – baza H2 (`jdbc:h2:mem:courier_dev_db`), konsola `/h2-console`, konto testowe `test` / `testtest` (tel. `123456789`), automatyczna symulacja kroków fizycznych.
- `prod` – baza PostgreSQL konfigurowana zmiennymi środowiskowymi `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_DDL_AUTO` (domyślnie `validate`) oraz nieblokujące potwierdzanie etapów fizycznych przez REST API.

## Uruchomienie i testy
```bash
# Uruchomienie aplikacji (port 8081)
./mvnw spring-boot:run

# Uruchomienie wszystkich grup testów (common -> dev -> prod)
./run-all-tests.sh

# Czyszczenie aktywnych i historycznych instancji procesów w lokalnej Camundzie 8
./clean-camunda.sh
```
