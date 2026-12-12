#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="${ROOT_DIR}/out/package"
ARCHIVE="${OUT_DIR}/CT_rebuild_source.tar.gz"

mkdir -p "$OUT_DIR"

tar \
  --exclude="frontend/node_modules" \
  --exclude="frontend/dist" \
  --exclude="backend/target" \
  --exclude="python-modules/.venv" \
  --exclude="out" \
  --exclude="*.log" \
  --exclude="*.pyc" \
  --exclude="__pycache__" \
  --exclude="backend/config/ai-providers.local.json" \
  --exclude="backend/config/ai-providers.secret" \
  -czf "$ARCHIVE" \
  -C "$(dirname "$ROOT_DIR")" \
  "$(basename "$ROOT_DIR")"

echo "$ARCHIVE"
