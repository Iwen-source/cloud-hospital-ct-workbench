# CT Workstation

从 `CT_Junior` 中抽取出的独立 CT 工作台项目，只保留工作台相关代码、示例数据和 3D 查看器。

## 项目结构

- `src/ct_workstation/app.py`: Streamlit 主工作台
- `src/ct_workstation/tools/read_ct_with_simpleitk.py`: SimpleITK 读取与导出示例
- `src/ct_workstation/viewers/head_ct_vtk_viewer.py`: 本地 VTK 3D 查看器
- `src/ct_workstation/viewers/trame_ct_service.py`: 可选 Trame 3D 服务
- `data/sample/simpleitk`: 内置示例 CT 数据
- `data/sample/vtk`: 内置 VTK 体数据
- `out`: 默认输出目录

## 运行

默认直接复用原项目环境：

```bash
cd /media/qiqi/P7000Z/WorkStation/medical/CT_Worksation
bash scripts/check_env.sh
bash scripts/run_workstation.sh
```

默认会使用同级旧环境：

```text
/media/qiqi/P7000Z/WorkStation/medical/CT_Junior/.venv
```

如果你的旧环境不在这个位置，先指定：

```bash
export CT_WORKSTATION_VENV=/你的/.venv
```

如果你仍然需要单独补依赖，再执行：

```bash
python -m pip install -r requirements.txt
```

启动 Streamlit 工作台：

```bash
PYTHONPATH=src streamlit run src/ct_workstation/app.py
```

等价地，也可以显式使用旧 `.venv`：

```bash
/media/qiqi/P7000Z/WorkStation/medical/CT_Junior/.venv/bin/streamlit run src/ct_workstation/app.py
```

运行 SimpleITK 示例：

```bash
PYTHONPATH=src python -m ct_workstation.tools.read_ct_with_simpleitk
```

运行本地 VTK 查看器：

```bash
PYTHONPATH=src python -m ct_workstation.viewers.head_ct_vtk_viewer
```

## 数据说明

- 默认读取 `data/sample/simpleitk`
- 如需外部数据，可设置环境变量 `CT_WORKSTATION_DATA_ROOT`
- CQ500 默认会尝试复用同级 `../CT_Junior/03_datasets/CQ500`
