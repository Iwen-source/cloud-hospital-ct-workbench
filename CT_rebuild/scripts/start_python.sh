#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "${PROJECT_DIR}/python-modules"
HOST="${CT_REBUILD_HOST:-0.0.0.0}"
PORT="${CT_REBUILD_PYTHON_PORT:-8018}"
LOG_DIR="${PROJECT_DIR}/logs"
LOG_FILE="${LOG_DIR}/ct-python-service.log"
STOP_REQUESTED=0

mkdir -p "${LOG_DIR}"

on_stop() {
  STOP_REQUESTED=1
  echo "$(date '+%F %T') stop requested, shutting down Python imaging service" | tee -a "${LOG_FILE}"
}
trap on_stop INT TERM

port_in_use() {
  if command -v ss >/dev/null 2>&1; then
    ss -ltn "sport = :${PORT}" | awk 'NR > 1 { found=1 } END { exit found ? 0 : 1 }'
    return $?
  fi
  if command -v lsof >/dev/null 2>&1; then
    lsof -iTCP:"${PORT}" -sTCP:LISTEN >/dev/null 2>&1
    return $?
  fi
  python3 - "${PORT}" <<'PY'
import socket
import sys
port = int(sys.argv[1])
sock = socket.socket()
sock.settimeout(0.2)
try:
    sys.exit(0 if sock.connect_ex(("127.0.0.1", port)) == 0 else 1)
finally:
    sock.close()
PY
}

if port_in_use; then
  echo "Port ${PORT} is already in use. Stop the existing Python imaging service before starting another one." | tee -a "${LOG_FILE}"
  exit 1
fi

if [[ ! -d .venv ]]; then
  python3 -m venv .venv
fi

source .venv/bin/activate
pip install -r requirements.txt
export PYTHONPATH="${PWD}/src"
export CT_REBUILD_DATA_ROOT="${CT_REBUILD_DATA_ROOT:-/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data}"
export CT_REBUILD_PROJECT_ROOT="${CT_REBUILD_PROJECT_ROOT:-${PROJECT_DIR}}"

echo "$(date '+%F %T') starting Python imaging service on ${HOST}:${PORT}" | tee -a "${LOG_FILE}"
while [[ "${STOP_REQUESTED}" -eq 0 ]]; do
  set +e
  uvicorn ct_rebuild_service.main:app --host "${HOST}" --port "${PORT}" >>"${LOG_FILE}" 2>&1
  status=$?
  set -e
  if [[ "${STOP_REQUESTED}" -ne 0 || "${status}" -eq 130 || "${status}" -eq 143 ]]; then
    break
  fi
  echo "$(date '+%F %T') Python imaging service exited with status ${status}; restarting in 3s" | tee -a "${LOG_FILE}"
  sleep 3
done

echo "$(date '+%F %T') Python imaging service stopped" | tee -a "${LOG_FILE}"
