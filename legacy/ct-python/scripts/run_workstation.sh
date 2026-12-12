#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VENV_DIR_DEFAULT="${PROJECT_DIR}/../CT_Junior/.venv"
VENV_DIR="${CT_WORKSTATION_VENV:-$VENV_DIR_DEFAULT}"
HOST="${CT_WORKSTATION_HOST:-127.0.0.1}"
PORT="${CT_WORKSTATION_PORT:-8611}"

if [[ ! -x "${VENV_DIR}/bin/streamlit" ]]; then
  echo "未找到可用 Streamlit: ${VENV_DIR}/bin/streamlit"
  echo "请设置 CT_WORKSTATION_VENV 指向原来的 .venv 目录。"
  exit 1
fi

cd "${PROJECT_DIR}"
export PYTHONPATH="${PROJECT_DIR}/src${PYTHONPATH:+:${PYTHONPATH}}"
export CT_WORKSTATION_DATA_ROOT="${CT_WORKSTATION_DATA_ROOT:-${PROJECT_DIR}/data}"

exec "${VENV_DIR}/bin/streamlit" run "${PROJECT_DIR}/src/ct_workstation/app.py" \
  --server.address "${HOST}" \
  --server.port "${PORT}" \
  --browser.gatherUsageStats false
