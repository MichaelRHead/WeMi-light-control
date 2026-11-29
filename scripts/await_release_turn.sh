#!/usr/bin/env bash
# ==============================================================================
# WeMi Light Control — Quota-Guarded Release Turn Watcher (await_release_turn.sh)
# ==============================================================================
# Polls origin/main:RELEASE_SIGN_OFF.md ONLY while an active release review
# (RELEASE_STATUS: IN_REVIEW) is progressing toward <agent_role> and <agent_role>
# is still PENDING for the current round.
#
# Quota Protection Invariants:
#   1. Immediate exit (no background loop, DO NOT RE-ARM) when RELEASE_STATUS is
#      APPROVED_FOR_PLAY_STORE, PROMOTED_TO_CLOSED_TESTING, or CURRENT_TURN is NONE.
#   2. Immediate exit (DO NOT RE-ARM) as soon as <agent_role> has SIGNED_OFF the
#      current (RELEASE_VERSION, ROUND_NUMBER), or for event-driven Stage 8
#      (`app_promoter`, triggered automatically via GitHub Actions).
#   3. Clamps MAX_WAIT_SEC <= 510s (8.5m) so exebox never hits its 9m50s RPC
#      deadline crash, and caps consecutive upstream idle waits to MAX_IDLE_REARMS=2
#      (~25m max) so stalled upstream stages can never drain 5-hour LLM quota.
#
# Usage:
#   bash scripts/await_release_turn.sh <agent_role> [poll_interval_sec] [max_wait_sec]
# ==============================================================================
set -euo pipefail

ROLE="${1:-}"
POLL_INTERVAL_SEC="${2:-15}"
MAX_WAIT_SEC="${3:-510}"
MAX_IDLE_REARMS="${MAX_IDLE_REARMS:-2}"

if [[ -z "${ROLE}" ]]; then
  echo "Usage: $0 <ux_and_cuj|discovery_and_grouping|telemetry_and_debugging|security_and_privacy|code_quality_and_testing|license_governance|app_promoter> [poll_interval_sec] [max_wait_sec]" >&2
  exit 2
fi

case "${ROLE}" in
  ux_and_cuj|discovery_and_grouping|telemetry_and_debugging|security_and_privacy|code_quality_and_testing|license_governance)
    ;;
  ai_studio_ux_cuj)
    echo "[RELEASE COORDINATOR] Note: legacy role 'ai_studio_ux_cuj' retired; mapping to 'ux_and_cuj'." >&2
    ROLE="ux_and_cuj"
    ;;
  app_promoter)
    echo "[RELEASE COORDINATOR] Role 'app_promoter' (Stage 8) is event-driven via .github/workflows/play-store-promote.yml on push to app/build.gradle.kts or RELEASE_SIGN_OFF.md."
    echo "[QUOTA GUARD] DO NOT RE-ARM await_release_turn.sh for app_promoter. Promotion runs automatically in GitHub Actions at zero LLM quota cost."
    exit 0
    ;;
  *)
    echo "[ERROR] Invalid agent role '${ROLE}'." >&2
    exit 2
    ;;
esac

if ! [[ "${POLL_INTERVAL_SEC}" =~ ^[1-9][0-9]*$ ]]; then
  echo "[ERROR] poll_interval_sec must be a positive integer, got '${POLL_INTERVAL_SEC}'." >&2
  exit 2
fi
if ! [[ "${MAX_WAIT_SEC}" =~ ^[1-9][0-9]*$ ]]; then
  echo "[ERROR] max_wait_sec must be a positive integer, got '${MAX_WAIT_SEC}'." >&2
  exit 2
fi
if ! [[ "${MAX_IDLE_REARMS}" =~ ^[0-9]+$ ]]; then
  echo "[ERROR] MAX_IDLE_REARMS must be a non-negative integer, got '${MAX_IDLE_REARMS}'." >&2
  exit 2
fi

# Clamp MAX_WAIT_SEC below exebox's ~590s (9m50s) BidiExecuteUvm RPC ceiling
if (( MAX_WAIT_SEC > 510 )); then
  MAX_WAIT_SEC=510
fi

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${REPO_ROOT}"

# Surface fast (<30ms) conversation context-bloat status if agy-usage is installed
if [[ -x "/home/antigravity/.gemini/usage/agy-usage" ]]; then
  /home/antigravity/.gemini/usage/agy-usage --check-self 2>/dev/null || true
fi

# Ensure only one watcher runs per role in this VM
PID_FILE="/tmp/wemi_await_release_turn_${ROLE}.pid"
if [[ -f "${PID_FILE}" ]]; then
  OLD_PID="$(cat "${PID_FILE}" 2>/dev/null || true)"
  if [[ -n "${OLD_PID}" && "${OLD_PID}" != "$$" ]] && kill -0 "${OLD_PID}" 2>/dev/null; then
    kill "${OLD_PID}" 2>/dev/null || true
  fi
fi
echo "$$" > "${PID_FILE}"
trap 'if [[ "$(cat "${PID_FILE}" 2>/dev/null || true)" == "$$" ]]; then rm -f "${PID_FILE}"; fi' EXIT

extract_field() {
  local content="$1"
  local key="$2"
  awk -v k="${key}" '
    /<!-- *RELEASE_STATE_BEGIN *-->/ { in_block=1; next }
    /<!-- *RELEASE_STATE_END *-->/   { in_block=0; next }
    in_block && !found && index($0, k ":") == 1 {
      line = $0
      sub(/^[^:]+:[ \t]*/, "", line)
      gsub(/\r$/, "", line)
      print line
      found = 1
    }
  ' <<< "${content}"
}

role_signoff_key() {
  case "$1" in
    discovery_and_grouping)   echo "SIGN_OFF_DISCOVERY_AND_GROUPING" ;;
    telemetry_and_debugging)  echo "SIGN_OFF_TELEMETRY_AND_DEBUGGING" ;;
    security_and_privacy)     echo "SIGN_OFF_SECURITY_AND_PRIVACY" ;;
    code_quality_and_testing) echo "SIGN_OFF_CODE_QUALITY_AND_TESTING" ;;
    license_governance)       echo "SIGN_OFF_LICENSE_GOVERNANCE" ;;
    ux_and_cuj)               echo "SIGN_OFF_UX_AND_CUJ" ;;
  esac
}

STATE_DIR="/home/antigravity/.gemini/usage/watcher_state"
mkdir -p "${STATE_DIR}" 2>/dev/null || STATE_DIR="/tmp"
REARM_FILE="${STATE_DIR}/rearms_${ROLE}_fallback.count"

START_TS="$(date +%s)"
FIRST_PASS=1
FETCH_FAILURES=0
MAX_FETCH_FAILURES=3

while true; do
  if git fetch origin main --quiet 2>/dev/null; then
    FETCH_FAILURES=0
  else
    FETCH_FAILURES=$(( FETCH_FAILURES + 1 ))
    echo "[RELEASE COORDINATOR] Warning: git fetch origin main failed (${FETCH_FAILURES}/${MAX_FETCH_FAILURES})." >&2
    if (( FETCH_FAILURES >= MAX_FETCH_FAILURES )); then
      echo "[RELEASE COORDINATOR] Aborting watcher after ${FETCH_FAILURES} consecutive git fetch failures."
      echo "[QUOTA GUARD] DO NOT RE-ARM await_release_turn.sh until GitHub connectivity is restored."
      exit 1
    fi
  fi

  if SIGN_OFF_CONTENT="$(git show origin/main:RELEASE_SIGN_OFF.md 2>/dev/null)"; then
    REL_VER="$(extract_field "${SIGN_OFF_CONTENT}" "RELEASE_VERSION")"
    VER_CODE="$(extract_field "${SIGN_OFF_CONTENT}" "VERSION_CODE")"
    ROUND_NUM="$(extract_field "${SIGN_OFF_CONTENT}" "ROUND_NUMBER")"
    REL_STATUS="$(extract_field "${SIGN_OFF_CONTENT}" "RELEASE_STATUS")"
    CUR_TURN="$(extract_field "${SIGN_OFF_CONTENT}" "CURRENT_TURN")"
    if [[ "${CUR_TURN}" == "ai_studio_ux_cuj" ]]; then
      CUR_TURN="ux_and_cuj"
    fi
    UX_SIGN="$(extract_field "${SIGN_OFF_CONTENT}" "SIGN_OFF_UX_AND_CUJ")"
    if [[ -z "${UX_SIGN}" ]]; then
      UX_SIGN="$(extract_field "${SIGN_OFF_CONTENT}" "SIGN_OFF_AI_STUDIO_UX_CUJ")"
    fi
    DISC_SIGN="$(extract_field "${SIGN_OFF_CONTENT}" "SIGN_OFF_DISCOVERY_AND_GROUPING")"
    ROLE_KEY="$(role_signoff_key "${ROLE}")"
    ROLE_SIGN="$(extract_field "${SIGN_OFF_CONTENT}" "${ROLE_KEY}")"
    if [[ -z "${ROLE_SIGN}" && "${ROLE}" == "ux_and_cuj" ]]; then
      ROLE_SIGN="${UX_SIGN}"
    fi
    ORIGIN_SHA="$(git rev-parse --short origin/main 2>/dev/null || echo "unknown")"

    REARM_FILE="${STATE_DIR}/rearms_${ROLE}_${REL_VER}_r${ROUND_NUM}.count"

    # 1. Direct CURRENT_TURN match -> Activate immediately!
    if [[ "${CUR_TURN}" == "${ROLE}" ]]; then
      if [[ "${ROLE}" != "ux_and_cuj" || "${REL_STATUS}" == "AWAITING_FINAL_CONCLUSION" || "${REL_STATUS}" == "AWAITING_UX_INITIATION" || "${REL_STATUS}" == "AWAITING_AI_STUDIO_INITIATION" ]]; then
        rm -f "${REARM_FILE}" 2>/dev/null || true
        echo "=================================================================="
        echo "[RELEASE COORDINATOR] Turn activated for '${ROLE}'!"
        echo "  RELEASE_VERSION : ${REL_VER} (versionCode = ${VER_CODE}, Round ${ROUND_NUM})"
        echo "  RELEASE_STATUS  : ${REL_STATUS}"
        echo "  CURRENT_TURN    : ${CUR_TURN}"
        echo "  ORIGIN_MAIN_SHA : ${ORIGIN_SHA}"
        echo "=================================================================="
        echo "Next steps for '${ROLE}':"
        echo "  1. git pull --rebase origin main"
        echo "  2. Execute your stage review checklist in RELEASE_PROCESS.md"
        if [[ "${ROLE}" == "ux_and_cuj" && "${REL_STATUS}" == "AWAITING_FINAL_CONCLUSION" ]]; then
          echo "  3. bash scripts/advance_release_turn.sh conclude \"<final approval summary>\""
        else
          echo "  3. bash scripts/advance_release_turn.sh sign_off ${ROLE} \"<verification summary>\""
        fi
        echo "  4. DO NOT re-arm await_release_turn.sh after signing off — end your turn cleanly!"
        exit 0
      fi
    fi

    # 2. Fallback for Stage 2 (discovery_and_grouping)
    if [[ "${ROLE}" == "discovery_and_grouping" ]]; then
      if [[ "${REL_STATUS}" == "IN_REVIEW" && "${UX_SIGN}" == SIGNED_OFF* && "${DISC_SIGN}" == "PENDING" ]]; then
        rm -f "${REARM_FILE}" 2>/dev/null || true
        echo "=================================================================="
        echo "[RELEASE COORDINATOR] UX & CUJ Stage 1 sign-off detected for '${ROLE}'!"
        echo "  RELEASE_VERSION : ${REL_VER} (versionCode = ${VER_CODE}, Round ${ROUND_NUM})"
        echo "  ORIGIN_MAIN_SHA : ${ORIGIN_SHA}"
        echo "=================================================================="
        exit 0
      fi
    fi

    # 3. Quota Guard A: No active release review in progress -> STOP IMMEDIATELY
    if [[ "${REL_STATUS}" == "APPROVED_FOR_PLAY_STORE" || "${REL_STATUS}" == "PROMOTED_TO_CLOSED_TESTING" || "${REL_STATUS}" == PROMOTED_TO_* || "${CUR_TURN}" == "NONE" || "${REL_STATUS}" == "AWAITING_UX_INITIATION" || "${REL_STATUS}" == "AWAITING_AI_STUDIO_INITIATION" || ( "${ROLE}" != "ux_and_cuj" && "${REL_STATUS}" == "AWAITING_FINAL_CONCLUSION" ) ]]; then
      rm -f "${REARM_FILE}" 2>/dev/null || true
      echo "[RELEASE COORDINATOR] No active review in progress (${REL_VER}: RELEASE_STATUS=${REL_STATUS}, CURRENT_TURN=${CUR_TURN})."
      echo "[QUOTA GUARD] DO NOT RE-ARM await_release_turn.sh between releases. End your turn cleanly now to preserve 5-hour quota."
      exit 0
    fi

    # 4. Quota Guard B: Specialist role already SIGNED_OFF this round -> STOP IMMEDIATELY
    if [[ "${ROLE}" != "ux_and_cuj" && "${ROLE_SIGN}" == SIGNED_OFF* ]]; then
      rm -f "${REARM_FILE}" 2>/dev/null || true
      echo "[RELEASE COORDINATOR] Role '${ROLE}' has already SIGNED_OFF ${REL_VER} Round ${ROUND_NUM} (CURRENT_TURN=${CUR_TURN}, RELEASE_STATUS=${REL_STATUS})."
      echo "[QUOTA GUARD] DO NOT RE-ARM await_release_turn.sh after signing off your stage. End your turn cleanly now."
      exit 0
    fi

    if (( FIRST_PASS == 1 )); then
      echo "[RELEASE COORDINATOR] Watching origin/main:RELEASE_SIGN_OFF.md for PENDING role '${ROLE}' during active ${REL_VER} Round ${ROUND_NUM} (CURRENT_TURN=${CUR_TURN}, poll=${POLL_INTERVAL_SEC}s, max_wait=${MAX_WAIT_SEC}s)..."
      FIRST_PASS=0
    fi
  fi

  NOW_TS="$(date +%s)"
  if (( NOW_TS - START_TS >= MAX_WAIT_SEC )); then
    PREV_COUNT=0
    if [[ -n "${REARM_FILE:-}" && -f "${REARM_FILE}" ]]; then
      PREV_COUNT="$(cat "${REARM_FILE}" 2>/dev/null || echo 0)"
    fi
    NEXT_COUNT=$(( PREV_COUNT + 1 ))
    if [[ -n "${REARM_FILE:-}" ]]; then
      echo "${NEXT_COUNT}" > "${REARM_FILE}" 2>/dev/null || true
    fi

    if (( NEXT_COUNT <= MAX_IDLE_REARMS )); then
      echo "[RELEASE COORDINATOR] Active IN_REVIEW wait window (${MAX_WAIT_SEC}s, ${NEXT_COUNT}/${MAX_IDLE_REARMS}) elapsed for PENDING role '${ROLE}' (upstream CURRENT_TURN=${CUR_TURN:-unknown})."
      echo "[QUOTA GUARD] Re-arm allowed (${NEXT_COUNT}/${MAX_IDLE_REARMS}): bash scripts/await_release_turn.sh ${ROLE}"
    else
      echo "[RELEASE COORDINATOR] Max consecutive upstream idle waits (${MAX_IDLE_REARMS} x ${MAX_WAIT_SEC}s) reached for '${ROLE}' while upstream remains at '${CUR_TURN:-unknown}'."
      echo "[QUOTA GUARD] DO NOT RE-ARM automatically — stop and wait for upstream completion or user prompt to protect your 5-hour quota."
    fi
    exit 0
  fi

  sleep "${POLL_INTERVAL_SEC}"
done
