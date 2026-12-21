#!/usr/bin/env bash
set -euo pipefail

# Skrypt czyszczący Camundę 8.9 ze wszystkich instancji procesów:
#   1. Anuluje wszystkie aktywne instancje (ACTIVE -> TERMINATED)
#   2. Usuwa historię wszystkich zakończonych i przerwanych instancji (COMPLETED, TERMINATED)
#
# Użycie:
#   ./clean-camunda.sh
#   CAMUNDA_URL=http://localhost:8080 ./clean-camunda.sh
#   CAMUNDA_TOKEN=<bearer_token> ./clean-camunda.sh

CAMUNDA_URL="${CAMUNDA_URL:-http://localhost:8080}"
CAMUNDA_URL="${CAMUNDA_URL%/}"
CAMUNDA_TOKEN="${CAMUNDA_TOKEN:-}"
PAGE_LIMIT=100
MAX_WAIT_LOOPS=30

for cmd in curl jq; do
  if ! command -v "$cmd" >/dev/null 2>&1; then
    echo "Błąd: wymagane narzędzie '$cmd' nie jest zainstalowane." >&2
    exit 1
  fi
done

CURL_AUTH=()
if [[ -n "$CAMUNDA_TOKEN" ]]; then
  CURL_AUTH=(-H "Authorization: Bearer ${CAMUNDA_TOKEN}")
fi

api_post() {
  local path="$1"
  local body="${2:-}"
  if [[ -n "$body" ]]; then
    curl -sS -w "\n%{http_code}" -X POST "${CAMUNDA_URL}${path}" \
      "${CURL_AUTH[@]}" \
      -H "Content-Type: application/json" \
      -d "$body"
  else
    curl -sS -w "\n%{http_code}" -X POST "${CAMUNDA_URL}${path}" \
      "${CURL_AUTH[@]}" \
      -H "Content-Type: application/json"
  fi
}

api_get() {
  local path="$1"
  curl -sS -w "\n%{http_code}" -X GET "${CAMUNDA_URL}${path}" \
    "${CURL_AUTH[@]}"
}

echo "Sprawdzanie połączenia z Camunda 8 (${CAMUNDA_URL})..."
topo_resp="$(api_get "/v2/topology" || true)"
topo_code="$(printf '%s\n' "$topo_resp" | tail -n1)"
if [[ "$topo_code" != "200" ]]; then
  echo "Błąd: Camunda nie odpowiada pod ${CAMUNDA_URL}/v2/topology (HTTP ${topo_code:-brak})." >&2
  exit 1
fi

echo "1/2 Szukanie i anulowanie aktywnych instancji procesów (ACTIVE)..."
canceled_count=0
for ((i = 1; i <= MAX_WAIT_LOOPS; i++)); do
  search_resp="$(api_post "/v2/process-instances/search" "{\"filter\":{\"state\":\"ACTIVE\"},\"page\":{\"limit\":${PAGE_LIMIT}}}")"
  search_code="$(printf '%s\n' "$search_resp" | tail -n1)"
  search_body="$(printf '%s\n' "$search_resp" | sed '$d')"

  if [[ "$search_code" != "200" ]]; then
    echo "Błąd podczas wyszukiwania aktywnych instancji (HTTP ${search_code}): ${search_body}" >&2
    exit 1
  fi

  mapfile -t active_keys < <(printf '%s' "$search_body" | jq -r '.items[]?.processInstanceKey // empty')
  if [[ "${#active_keys[@]}" -eq 0 ]]; then
    break
  fi

  for key in "${active_keys[@]}"; do
    cancel_resp="$(api_post "/v2/process-instances/${key}/cancellation" "{}" || true)"
    cancel_code="$(printf '%s\n' "$cancel_resp" | tail -n1)"
    if [[ "$cancel_code" == "204" || "$cancel_code" == "200" ]]; then
      ((canceled_count += 1))
    fi
  done

  sleep 0.5
done

# Upewnienie się, że żadna aktywna instancja nie została
final_active_resp="$(api_post "/v2/process-instances/search" '{"filter":{"state":"ACTIVE"},"page":{"limit":1}}')"
final_active_code="$(printf '%s\n' "$final_active_resp" | tail -n1)"
final_active_body="$(printf '%s\n' "$final_active_resp" | sed '$d')"
if [[ "$final_active_code" == "200" ]]; then
  remaining_active="$(printf '%s' "$final_active_body" | jq -r '.items | length')"
  if [[ "$remaining_active" -gt 0 ]]; then
    echo "Ostrzeżenie: nadal pozostają aktywne instancje (${remaining_active}+). Spróbuj uruchomić skrypt ponownie za chwilę." >&2
  fi
fi
echo "   Anulowano aktywnych instancji: ${canceled_count}"

echo "2/2 Usuwanie historii zakończonych i przerwanych instancji..."
batch_resp="$(api_post "/v2/process-instances/deletion" '{"filter":{"state":{"$in":["COMPLETED","TERMINATED"]}}}' || true)"
batch_code="$(printf '%s\n' "$batch_resp" | tail -n1)"
batch_body="$(printf '%s\n' "$batch_resp" | sed '$d')"

if [[ "$batch_code" == "200" || "$batch_code" == "202" ]]; then
  batch_key="$(printf '%s' "$batch_body" | jq -r '.batchOperationKey // empty')"
  echo "   Zlecono zbiorcze usuwanie (batchOperationKey=${batch_key:-brak})."
  if [[ -n "$batch_key" ]]; then
    for ((i = 1; i <= MAX_WAIT_LOOPS; i++)); do
      op_resp="$(api_get "/v2/batch-operations/${batch_key}" || true)"
      op_code="$(printf '%s\n' "$op_resp" | tail -n1)"
      op_body="$(printf '%s\n' "$op_resp" | sed '$d')"
      if [[ "$op_code" == "200" ]]; then
        op_state="$(printf '%s' "$op_body" | jq -r '.state // empty')"
        if [[ "$op_state" == "COMPLETED" ]]; then
          echo "   Batch zakończony (COMPLETED)."
          break
        elif [[ "$op_state" == "FAILED" || "$op_state" == "CANCELED" ]]; then
          echo "   Uwaga: operacja batch zakończona stanem ${op_state}: ${op_body}" >&2
          break
        fi
      fi
      sleep 0.5
    done
  fi
else
  # Fallback: usuwanie pojedynczo po kluczach, jeśli batch deletion nie jest wspierane / odrzuciło filtr
  deleted_count=0
  for ((i = 1; i <= MAX_WAIT_LOOPS; i++)); do
    hist_resp="$(api_post "/v2/process-instances/search" "{\"filter\":{},\"page\":{\"limit\":${PAGE_LIMIT}}}")"
    hist_code="$(printf '%s\n' "$hist_resp" | tail -n1)"
    hist_body="$(printf '%s\n' "$hist_resp" | sed '$d')"

    if [[ "$hist_code" != "200" ]]; then
      echo "Błąd podczas wyszukiwania instancji do usunięcia (HTTP ${hist_code}): ${hist_body}" >&2
      exit 1
    fi

    mapfile -t keys_to_delete < <(printf '%s' "$hist_body" | jq -r '.items[]? | select(.state != "ACTIVE") | .processInstanceKey // empty')
    if [[ "${#keys_to_delete[@]}" -eq 0 ]]; then
      break
    fi

    for key in "${keys_to_delete[@]}"; do
      del_resp="$(api_post "/v2/process-instances/${key}/deletion" "{}" || true)"
      del_code="$(printf '%s\n' "$del_resp" | tail -n1)"
      if [[ "$del_code" == "204" || "$del_code" == "200" ]]; then
        ((deleted_count += 1))
      fi
    done

    sleep 0.5
  done
  echo "   Zlecono usunięcie instancji: ${deleted_count}"
fi

echo "Gotowe! (Usuwanie historii w Camundzie 8 jest asynchroniczne — w Operate może zniknąć po kilku sekundach)."
