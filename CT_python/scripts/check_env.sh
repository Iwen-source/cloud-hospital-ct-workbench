#!/usr/bin/env bash
set -euo pipefail

PROJECT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
VENV_DIR_DEFAULT="${PROJECT_DIR}/../CT_Junior/.venv"
VENV_DIR="${CT_WORKSTATION_VENV:-$VENV_DIR_DEFAULT}"

if [[ ! -x "${VENV_DIR}/bin/python" ]]; then
  echo "未找到可用 Python: ${VENV_DIR}/bin/python"
  echo "请设置 CT_WORKSTATION_VENV 指向原来的 .venv 目录。"
  exit 1
fi

export PYTHONPATH="${PROJECT_DIR}/src${PYTHONPATH:+:${PYTHONPATH}}"
export CT_WORKSTATION_DATA_ROOT="${CT_WORKSTATION_DATA_ROOT:-${PROJECT_DIR}/data}"

echo "PROJECT_DIR=${PROJECT_DIR}"
echo "VENV_DIR=${VENV_DIR}"
echo "PYTHONPATH=${PYTHONPATH}"
echo "CT_WORKSTATION_DATA_ROOT=${CT_WORKSTATION_DATA_ROOT}"

"${VENV_DIR}/bin/python" -c "import streamlit, SimpleITK, vtk; import ct_workstation.app; print('依赖和项目导入检查通过')"
