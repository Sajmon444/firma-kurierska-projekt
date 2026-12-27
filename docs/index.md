# Dokumentacja procesu doręczenia

Katalog opisuje proces doręczenia przesyłki (`doreczenie_przesylki`) zrealizowany w Spring Boot i Camunda 8.9 Self-Managed. Każda sekcja odwołuje się bezpośrednio do definicji BPMN (`src/main/resources/bpmn/doreczenie.bpmn`), klas w `src/main/java` oraz konfiguracji w `src/main/resources`.

## Spis treści

1. [Proces doręczenia (`proces-doreczenia.md`)](proces-doreczenia.md) — diagram BPMN, tory odpowiedzialności, przebieg krok po kroku, tabela workerów, błędy BPMN i timery.
2. [Cykl życia i model danych (`cykl-zycia-i-model-danych.md`)](cykl-zycia-i-model-danych.md) — stany `PackageStatus`, encje JPA (`packages`, `couriers`, `users`), enumy i zasady spójności danych.
3. [API i bezpieczeństwo (`api-i-bezpieczenstwo.md`)](api-i-bezpieczenstwo.md) — endpointy HTML i REST, formularze statyczne, DTO, walidacja, obsługa błędów HTTP, sesja i CSRF.
4. [Profile i konfiguracja (`profile-i-konfiguracja.md`)](profile-i-konfiguracja.md) — różnice między profilami `dev` i `prod`, zmienne środowiskowe, obsługa `AwaitingConfirmationException` oraz skrypt `clean-camunda.sh`.
5. [Testy (`testy.md`)](testy.md) — grupy `@Tag("common")`, `@Tag("dev")`, `@Tag("prod")`, zakres klas testowych i uruchamianie przez `run-all-tests.sh`.

## Sugerowana kolejność czytania

Jeśli poznajesz projekt po raz pierwszy, zacznij od [procesu doręczenia](proces-doreczenia.md), a następnie przejdź do [cyklu życia i modelu danych](cykl-zycia-i-model-danych.md). Szczegóły integracji z przeglądarką i uruchomienia lokalnego znajdziesz w [API i bezpieczeństwie](api-i-bezpieczenstwo.md) oraz [profilach i konfiguracji](profile-i-konfiguracja.md).
