#!/usr/bin/env bash
# Captures UI evidence for the use cases in doc/03-use-cases-and-test-evidence.md.
# Phases (the backend is restarted with a clean in-memory database for each):
#   D  backend stopped        -> UC-16 step 3
#   A  gateway unreachable    -> UC-01..UC-11, UC-13, UC-14, UC-16
#   B  RETRIEVAL_THRESHOLD=0.99 -> UC-12
#   C  gateway from your environment (LLM_GATEWAY_BASE_URL, LLM_GATEWAY_API_KEY, LLM_CHAT_MODEL) -> UC-15
# Credentials are read from the environment only and are never written to any file.
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BACKEND_PORT="${BACKEND_PORT:-8081}"
UI_PORT="${UI_PORT:-4200}"
command -v node >/dev/null 2>&1 || export PATH="$HOME/.local/node/bin:$PATH"
PIDS="$ROOT/e2e/results/pids"; mkdir -p "$ROOT/e2e/results" "$PIDS"
LOGS="${E2E_LOG_DIR:-/tmp}"
GW_URL="${LLM_GATEWAY_BASE_URL:-}"; GW_KEY="${LLM_GATEWAY_API_KEY:-}"; GW_MODEL="${LLM_CHAT_MODEL:-global.anthropic.claude-sonnet-5-5}"

wait_for() { for _ in $(seq 1 "${3:-90}"); do curl -s -m 2 -o /dev/null "$1" && return 0; sleep 1; done; echo "timeout waiting for $2"; return 1; }
stop_pid() { local f="$PIDS/$1.pid"; [ -f "$f" ] || return 0; local p; p=$(cat "$f"); kill "$p" 2>/dev/null; for _ in $(seq 1 10); do kill -0 "$p" 2>/dev/null || break; sleep 1; done; kill -9 "$p" 2>/dev/null; rm -f "$f"; }
start_backend() { # $1 = gateway url, $2 = key, $3 = model, $4 = threshold
  stop_pid backend
  ( cd "$ROOT"
    DB_URL="jdbc:h2:mem:e2e$RANDOM;DB_CLOSE_DELAY=-1" SERVER_PORT="$BACKEND_PORT" SPRING_PROFILES_ACTIVE=offline \
      LLM_GATEWAY_BASE_URL="$1" LLM_GATEWAY_API_KEY="$2" LLM_CHAT_MODEL="$3" RETRIEVAL_THRESHOLD="$4" \
      setsid nohup java -jar target/fraud-dispute-agent-0.1.0-SNAPSHOT.jar > "$LOGS/e2e-backend.log" 2>&1 < /dev/null &
    echo $! > "$PIDS/backend.pid" )
  wait_for "http://localhost:$BACKEND_PORT/actuator/health" backend 120
}
run_phase() { ( cd "$ROOT/e2e" && npx playwright test "$@" ); }

PHASES="${PHASES:-DABC}"
if [ "$PHASES" = "DABC" ]; then rm -f "$ROOT/e2e/results/results.jsonl"; rm -rf "$ROOT"/doc/evidence/UC-*; fi
[ -f "$ROOT/target/fraud-dispute-agent-0.1.0-SNAPSHOT.jar" ] || (cd "$ROOT" && mvn -B -q -DskipTests package)

echo "{ \"/api\": { \"target\": \"http://localhost:$BACKEND_PORT\", \"secure\": false }, \"/actuator\": { \"target\": \"http://localhost:$BACKEND_PORT\", \"secure\": false } }" > /tmp/e2e-proxy.json
if ! curl -s -m 2 -o /dev/null "http://localhost:$UI_PORT"; then
  ( cd "$ROOT/frontend"
    setsid nohup npx ng serve --port "$UI_PORT" --proxy-config /tmp/e2e-proxy.json > "$LOGS/e2e-frontend.log" 2>&1 < /dev/null &
    echo $! > "$PIDS/frontend.pid" )
fi
wait_for "http://localhost:$UI_PORT" frontend 120 || exit 1

[[ "$PHASES" == *D* ]] && { echo "== Phase D (backend stopped)"; stop_pid backend; run_phase tests/phase-d.spec.ts; }
[[ "$PHASES" == *A* ]] && { echo "== Phase A (gateway unreachable)"; start_backend "http://localhost:1" "none" "$GW_MODEL" 0.2 && run_phase tests/phase-a.spec.ts; }
[[ "$PHASES" == *B* ]] && { echo "== Phase B (threshold 0.99)"; start_backend "http://localhost:1" "none" "$GW_MODEL" 0.99 && run_phase tests/phase-b.spec.ts; }
if [[ "$PHASES" != *C* ]]; then :
elif [ -n "$GW_URL" ] && [ -n "$GW_KEY" ]; then
  echo "== Phase C (configured gateway)"; start_backend "$GW_URL" "$GW_KEY" "$GW_MODEL" 0.2 && run_phase tests/phase-c.spec.ts
else
  echo "== Phase C skipped: LLM_GATEWAY_BASE_URL / LLM_GATEWAY_API_KEY not set"
fi
stop_pid backend; stop_pid frontend
echo "Results: $ROOT/e2e/results/results.jsonl"
