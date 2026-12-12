#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

find "$ROOT_DIR" -type d \( -name target -o -name node_modules -o -name .venv -o -name __pycache__ \) -prune -exec rm -rf {} +
rm -rf "$ROOT_DIR/frontend/dist"
find "$ROOT_DIR/out" -mindepth 1 -maxdepth 1 -exec rm -rf {} + 2>/dev/null || true
find "$ROOT_DIR" -type f \( -name "*.log" -o -name "*.pyc" \) -delete
rm -f "$ROOT_DIR/backend/config/ai-providers.local.json"
rm -f "$ROOT_DIR/backend/config/ai-providers.secret"

echo "Cleaned generated files and local secrets from $ROOT_DIR"
