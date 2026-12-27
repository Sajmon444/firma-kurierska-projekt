# API i bezpieczeństwo

Dokument opisuje endpointy HTTP i REST, statyczne strony HTML, kontrakty DTO, reguły walidacji oraz konfigurację Spring Security.

## Endpointy aplikacji

### Strony i formularze HTML
| Metoda | Ścieżka | Kontroler | Dostęp | Działanie |
|---|---|---|---|---|
| `GET` | `/` | `UserRegistrationController.home` | publiczny | Przekierowuje na `/home.html` (zalogowany) lub `/rejestracja/logowanie.html` |
| `POST` | `/login` | `UserLoginController.login` | publiczny | Weryfikuje login i hasło, zapisuje sesję HTTP, przekierowuje na `/home.html` lub z powrotem na logowanie z parametrem `error` |
| `POST` | `/register` | `UserRegistrationController.register` | publiczny | Tworzy konto użytkownika, uruchamia sesję HTTP, przekierowuje na `/home.html` lub na formularz rejestracji z parametrem `error` |
| `POST` | `/logout` | Spring Security | zalogowany | Unieważnia sesję HTTP, usuwa ciasteczko `JSESSIONID` i przekierowuje na `/rejestracja/logowanie.html` |
| `POST` | `/doreczenie/nadaj` | `PackageDispatchController.dispatchPackage` | zalogowany | Waliduje formularz nadania, uruchamia proces `doreczenie_przesylki`, przekierowuje na `/home.html` lub `/doreczenie/nadaj-paczke.html?error=...` |

### REST API (`/api/**`)
| Metoda | Ścieżka | Kontroler | Odpowiedź | Działanie |
|---|---|---|---|---|
| `GET` | `/api/doreczenie/paczki` | `PackageDispatchController.getUserPackages` | `UserPackagesResponse` | Zwraca listy paczek nadanych (`sent`) i oczekiwanych (`expected`) dla zalogowanego użytkownika |
| `POST` | `/api/doreczenie/paczki/{id}/umiesc` | `PackageDispatchController.confirmPackagePlaced` | `PackageSummaryDto` | Potwierdza umieszczenie paczki w punkcie nadania (wymaga zgodności `senderLogin` z zalogowanym użytkownikiem) |
| `POST` | `/api/doreczenie/paczki/{id}/odbior-kuriera` | `PackageDispatchController.confirmCourierPickup` | `PackageSummaryDto` | Potwierdza odbiór paczki z punktu nadania przez kuriera (jeśli nie minął termin) |

## Formularze statyczne (`src/main/resources/static/`)

- `rejestracja/logowanie.html` — formularz logowania (`POST /login`).
- `rejestracja/rejestracja.html` — formularz rejestracji (`POST /register`).
- `home.html` — panel użytkownika pobierający listy przesyłek z `GET /api/doreczenie/paczki`.
- `doreczenie/nadaj-paczke.html` — formularz nadania przesyłki (`POST /doreczenie/nadaj`).
- `common.css`, `common.js` — wspólne style oraz obsługa tokenu CSRF i komunikatów błędów w przeglądarce.

## Kontrakty DTO

### `PackageDispatchRequest` (wejście formularza `POST /doreczenie/nadaj`)
Pola: `recipientName`, `recipientPhone`, `recipientEmail` (opcjonalne), `deliveryType`, `street`, `postalCode`, `city`, `lockerCode`, `lockerCity`, `packageSize`, `weight`, `notes` (opcjonalne).

### `PackageSummaryDto` (element listy i odpowiedź operacji `POST`)
```json
{
  "id": 1,
  "recipientName": "Jan Kowalski",
  "recipientPhone": "500600700",
  "deliveryType": "HOME",
  "street": "ul. Kwiatowa 5",
  "postalCode": "30-001",
  "city": "Kraków",
  "lockerCode": null,
  "lockerCity": null,
  "packageSize": "MEDIUM",
  "weight": 2.5,
  "labelCode": "123456789012",
  "region": "Małopolska",
  "route": "HUB-KRA -> KRA-04",
  "assignedCourier": "Kurier-MALOPOLSKA-02",
  "subArea": "Rejon-04",
  "deliveryOrder": 1,
  "pickupCode": null,
  "status": "Przypisana do kuriera"
}
```

### `UserPackagesResponse` (`GET /api/doreczenie/paczki`)
Zawiera pola `login`, `sent` (lista `PackageSummaryDto`) oraz `expected` (lista `PackageSummaryDto` wyszukana po numerze telefonu odbiorcy z wykluczeniem własnych przesyłek).

## Walidacja danych wejściowych

- **Rejestracja (`UserRegistrationService`)**:
  - `login`: wymagany, minimum 3 znaki, unikalny;
  - `phone`: normalizowany przez `normalizePhone` (usuwa spacje, myślniki, nawiasy oraz prefiksy `+48` i `0048`), musi mieć dokładnie 9 cyfr i być unikalny;
  - `password`: minimum 6 znaków, zgodne z `confirmPassword`.
- **Nadanie paczki (`PackageDispatchService`)**:
  - `recipientName`: niepuste;
  - `recipientPhone`: normalizacja `UserRegistrationService.normalizePhone`;
  - `deliveryType`: `HOME`/`DOM` lub `LOCKER`/`SKRYTKA`;
  - `packageSize`: `SMALL`/`S`, `MEDIUM`/`M` lub `LARGE`/`L`;
  - `weight`: liczba skończona z zakresu `(0, 1000]`;
  - dla `HOME`: wymagane `street`, `postalCode` (format `^\d{2}-\d{3}$`), `city`;
  - dla `LOCKER`: wymagane `lockerCode`, `lockerCity`.

## Obsługa błędów HTTP

Klasa `GlobalWebExceptionHandler` obsługuje wyjątki dla ścieżek zaczynających się od `/api/` (dla pozostałych ścieżek przekazuje wyjątek dalej):

| Sytuacja | Kod HTTP | Treść odpowiedzi |
|---|---|---|
| Brak sesji dla `/api/**` | `401 Unauthorized` | `{"error":"Wymagane zalogowanie."}` |
| `IllegalArgumentException` w `/api/**` | `400 Bad Request` | `{"error":"<komunikat wyjątku>"}` |
| `IllegalStateException` w `/api/**` | `409 Conflict` | `{"error":"<komunikat wyjątku>"}` |

## Konfiguracja bezpieczeństwa (`SecurityConfig`)

- **Uwierzytelnianie sesyjne**: `WebSessionAuthenticator` zapisuje obiekt `UsernamePasswordAuthenticationToken` z rolą `ROLE_USER` w `HttpSessionSecurityContextRepository`.
- **Hashowanie haseł**: `BCryptPasswordEncoder`.
- **Ochrona CSRF**: `CookieCsrfTokenRepository.withHttpOnlyFalse()` z filtrem `CsrfCookieFilter`, który wymusza wygenerowanie tokenu CSRF i wysłanie go w ciasteczku (wyjątek: `/h2-console/**`, gdy `spring.h2.console.enabled=true`).
- **Ścieżki publiczne**: `/`, `/login`, `/register`, `/rejestracja/**`, `/common.css`, `/common.js`, `/favicon.ico`, `/error` oraz `/h2-console/**` (tylko przy włączonej konsoli H2).
- **Brak autoryzacji na stronach HTML**: przekierowanie na `/rejestracja/logowanie.html`.
- **Nagłówki ramek**: `frameOptions().sameOrigin()` włączane wyłącznie razem z konsolą H2.
