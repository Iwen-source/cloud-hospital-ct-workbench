# CT 影像数据从哪里来

> 结论先放前面：**仓库里没有 CT 影像数据，这是故意的，不是漏传。** 代码、SQL、文档都在仓库里；影像体积 15 GB 以上，GitHub 收不了，也不该收。fork 之后按本文导入一份本地数据即可。

## 为什么不在仓库里

| 限制 | 数值 |
| --- | --- |
| GitHub 单文件上限 | 100 MB |
| 仓库建议体积 | 1 GB 以内 |
| 本项目影像数据 | 约 15 GB（CQ500 491 个病例 + 标注掩码） |

`.gitignore` 明确排除了三个数据目录：

```
legacy/ct-python/data/
ct-workbench/data/
**/ct-data/
```

Git LFS 也不适合：免费额度 1 GB 存储 / 1 GB 月流量，放不下，且 fork 者拉取还要额外配置。

## 数据目录长什么样

影像根目录（默认 `legacy/ct-python/data`，可用环境变量覆盖）按 CT 服务与 Python 影像服务共同约定的布局组织：

```
<data>/
├── CQ500/CQ500_orig/
│   ├── CQ500CT1 CQ500CT1/Unknown Study/CT Plain/result.nii.gz
│   ├── CQ500CT2 CQ500CT2/Unknown Study/CT Plain/result.nii.gz
│   ├── …
│   ├── reads.csv                        # 病例诊断分类
│   └── prediction_probabilities.csv     # 标注投票
├── CT artifact annotation/output/
│   └── CQ500-CT-<n>/artifact_mask.nii.gz   # 金属伪影掩码，前端叠加用
└── sample/                               # 少量样例，便于快速验证
```

后端发现的病例 = `CQ500_orig` 下形如 `CQ500CT<n> …` 的目录，读其中的 `result.nii.gz`。

两套服务读的是同一个根目录，只是环境变量名不同：

| 侧 | 环境变量 | 默认值 |
| --- | --- | --- |
| Java（ct-service） | `CT_DATA_PATH` | `<ct-workbench>/data` |
| Python（影像服务） | `CT_REBUILD_DATA_ROOT` | `legacy/ct-python/data` |

## 怎么拿到 CQ500

CQ500 是公开的颅脑 CT 研究数据集（Qure.ai / IIT Delhi 发布，Chilamkurthy 等，Lancet 2018），面向研究用途免费提供，但需要在发布方页面申请/下载，不能直接转载。

拿到原始压缩包后解压，得到按病例分目录的 NIfTI 文件，然后：

```powershell
# 导入全部病例（同分区自动用硬链接，不额外占空间）
pwsh -File scripts/import-cq500.ps1 -Source "D:\CQ500\CQ500_dataset" -DataDir "D:\ct-data"

# 只导入前 30 例，快速验证
pwsh -File scripts/import-cq500.ps1 -Source "D:\CQ500\CQ500_dataset" -DataDir "D:\ct-data" -Limit 30
```

脚本参数：

| 参数 | 作用 |
| --- | --- |
| `-Source` | CQ500 原始目录；不给则自动探测 `E:\Myriad Intelligence Hub\MyriadHub\data\ct\cq500` |
| `-DataDir` | 目标影像根目录，默认 `E:\ctdata` |
| `-Limit N` | 只导前 N 例，0 为全部 |
| `-RelinkDatabase` | 导入后把数据库里 `/ct-data/...` 形式的路径改写成新目录（需要 psql） |
| `-SkipFixOrientation` | 跳过轴序修正，仅在源数据已经是 `512×512×30` 时使用 |

### 轴序问题的由来

上游导出脚本把 `(z, y, x)` 数组当成了 `(x, y, z)` 写进 NIfTI，读出来是 `30×512×512`，层厚被记到面内轴上，切片会显示成一条细线。导入脚本默认会转置成 `512×512×30`——转置会断开硬链接、实际占盘，重复执行会自动跳过已修正的文件。

### 中文路径的坑

SimpleITK 打不开含中文的路径，而仓库目录名可能含中文。所以 `scripts/start.ps1` 会用 **目录联接（junction）** 把 `E:\ctdata` 指到 `<仓库>/legacy/ct-python/data`，再把 ASCII 路径注入环境变量。联接本身不占空间，删除时务必用：

```powershell
cmd /c rmdir E:\ctdata        # 正确：只删联接
# 不要用 Remove-Item -Recurse E:\ctdata —— 会连真实数据一起删
```

## 没有数据时能跑什么

| 功能 | 无数据时 |
| --- | --- |
| 医院端（登录、挂号、接诊、处方、收费、药房） | 正常，全部走数据库，不依赖影像 |
| CT 工作台页面与交互 | 打得开，但病例列表为空、影像接口报错 |
| 影像分析（切片、直方图、3D、伪影检测、AI 报告） | 不可用，需要至少一个病例的 `result.nii.gz` |

## 想 fork 后立刻看到影像效果

两条路，按需选：

1. **只放 1–2 个病例**：`import-cq500.ps1 -Limit 2`，磁盘占用几百 MB，够跑通三视图与 AI 报告。
2. **想看满屏病例**：全量导入，15 GB 左右，建议放 D 盘或其它非系统盘。

如果后续需要，我可以把 1–2 例脱敏样例打成压缩包发到 GitHub Release（单文件 100 MB 限制内），fork 者下载解压后直接 `-Source` 指过去——这需要单独确认，因为 Release 资产也计入仓库流量。