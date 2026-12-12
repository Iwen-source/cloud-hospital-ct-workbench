#!/usr/bin/env bash
set -euo pipefail

HOST="${CT_REBUILD_HEALTH_HOST:-127.0.0.1}"
PORT="${CT_REBUILD_PYTHON_PORT:-8018}"
URL="http://${HOST}:${PORT}/api/health"

curl -fsS "${URL}"
echo
