# CT 影像数据从哪里来

> 结论先放前面：**仓库里没有 CT 影像数据，这是故意的，不是漏传。** 代码、SQL、文档都在仓库里；影像体积 15 GB 以上，GitHub 收不了，也不该收。fork 之后按本文下载、转换、导入一份本地数据即可。

## 数据出处：CQ500

本项目所有 CT 影像都来自公开研究数据集 **CQ500**：

| 项 | 内容 |
| --- | --- |
| 发布方 | Qure.ai 与印度新德里 CARING 影像研究中心（Centre for Advanced Research in Imaging, Neurosciences and Genomics）合作发布 |
| 规模 | 491 个病例、193,317 张切片，全部匿名化 |
| 标注 | 三位放射科医师（分别 8 / 12 / 20 年阅片经验）独立标注，含出血、骨折、占位、脑积水等大类 |
| 许可 | 数据本体 CC BY-NC-SA 4.0，单个内容受 EULA 约束——可非商业使用，改动（如自定义标注）需同协议公开 |
| 下载页 | <http://headctstudy.qure.ai/dataset> |
| 论文 | Chilamkurthy S, Ghosh R, Tanamala S, et al. *Deep learning algorithms for detection of critical findings in head CT scans: a retrospective study.* Lancet, 2018 |

下载页不是直链：填一张表（姓名、单位、邮箱、电话）并勾选同意 CC BY-NC-SA 与 EULA 后，才会给下载地址。这也意味着**任何人都不该把这个数据集转存进自己的仓库**——这也是本项目不把影像一起提交的原因之一。

> 2026-12 记录：该站点在本机网络环境下间歇性返回 502。如果打不开，可以先看 [Wayback 快照](http://web.archive.org/web/20241112092754/http://headctstudy.qure.ai/dataset) 了解页面与协议内容，换个网络环境或过段时间再取下载链接。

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

## fork 之后的完整流程

官方只发布 **DICOM**，而本项目读取的是 **NIfTI 体数据**（`result.nii.gz`）。中间这一步转换已经做成仓库里的脚本：`scripts/convert-cq500.py`。

### 1. 下载并解压

在下载页填表拿到链接，下完解压到任意目录（建议非系统盘、纯英文路径），例如 `E:\cq500-dicom`。解压后应能看到形如 `CQ500CT1 CQ500CT1/Unknown Study/CT Plain/` 的病例目录。

### 2. DICOM → NIfTI

```powershell
# 依赖：pip install SimpleITK
python scripts/convert-cq500.py --dicom-root E:\cq500-dicom --out E:\cq500-nifti
```

脚本对每个病例只取标注所用的平扫厚层序列（目录名含 `Plain`；薄层 `1.0mm` 会被跳过，否则体积翻好几倍），输出：

```
E:\cq500-nifti\volumes\CQ500-CT-<n>.nii.gz
```

已经转换过的病例会被跳过，可以中断后重跑。全部 491 例在普通机械盘上大约需要 20–40 分钟。

### 3. 导入到项目数据目录

```powershell
# 全部导入（目标盘与源同分区时自动用硬链接，不额外占空间）
pwsh -File scripts/import-cq500.ps1 -Source E:\cq500-nifti -DataDir E:\ctdata

# 只导前 2 例，先验证链路
pwsh -File scripts/import-cq500.ps1 -Source E:\cq500-nifti -DataDir E:\ctdata -Limit 2
```

导入脚本会把每例写成 `CQ500\CQ500_orig\CQ500CT<n> CQ500CT<n>\Unknown Study\CT Plain\result.nii.gz`，后端就是靠这个目录命名发现病例的。

| 参数 | 作用 |
| --- | --- |
| `-Source` | 上一步的输出目录（需要其下有 `volumes/`） |
| `-DataDir` | 目标影像根目录，默认 `E:\ctdata` |
| `-Limit N` | 只导前 N 例，0 为全部 |
| `-RelinkDatabase` | 导入后把数据库里旧的 `/ct-data/...` 路径改写成新目录（需要 psql） |
| `-SkipFixOrientation` | 跳过轴序检查，仅在源数据已是正确 `512×512×30` 时使用 |

### 4. 启动并验证

```powershell
pwsh -File scripts/start.ps1
```

打开 <http://127.0.0.1:5173>，病例列表出现 `CQ500CT1` 之类的条目、右侧切片能正常滚动，就说明数据通了。

## 关于掩码（可选）

前端「金属伪影」叠加层读的是 `CT artifact annotation/output/CQ500-CT-<n>/artifact_mask.nii.gz`。CQ500 官方并不提供这份掩码，它是另外一层标注产物。**没有掩码不影响主流程**：病例照常读取、切片、3D、AI 报告都能用，只是伪影叠加层不显示。

## 数据目录长什么样

```
<data>/
├── CQ500/CQ500_orig/
│   ├── CQ500CT1 CQ500CT1/Unknown Study/CT Plain/result.nii.gz
│   ├── CQ500CT2 CQ500CT2/Unknown Study/CT Plain/result.nii.gz
│   ├── …
│   ├── reads.csv                        # 病例诊断分类
│   └── prediction_probabilities.csv     # 标注投票
├── CT artifact annotation/output/
│   └── CQ500-CT-<n>/artifact_mask.nii.gz   # 金属伪影掩码，前端叠加用（可选）
└── sample/                               # 少量样例，便于快速验证
```

两套服务读的是同一个根目录，只是环境变量名不同：

| 侧 | 环境变量 | 默认值 |
| --- | --- | --- |
| Java（ct-service） | `CT_DATA_PATH` | `<ct-workbench>/data` |
| Python（影像服务） | `CT_REBUILD_DATA_ROOT` | `legacy/ct-python/data` |

## 轴序问题的由来

更早的导出脚本把 NumPy 的 `(z, y, x)` 数组直接当成 `(x, y, z)` 写进 NIfTI，读出来是 `30×512×512`：层厚被记到面内轴上，切片会显示成一条细线。

现在仓库里的 `scripts/convert-cq500.py` 用 `SimpleITK` 的 `ImageSeriesReader` 直接读序列再写 NIfTI，轴序与 `spacing` 都是对的（`512×512×30`），不需要额外的转置。`scripts/fix-nifti-orientation.py` 保留下来是为了兼容早期已经转好的旧数据，遇到正确轴序的文件会自动跳过。

## 中文路径的坑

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

`-Limit 2` 导入两例即可，磁盘占用几百 MB，够跑通三视图与 AI 报告；想看满屏病例再全量导入（15 GB 左右）。