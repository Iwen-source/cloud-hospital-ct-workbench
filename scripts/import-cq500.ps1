<#
.SYNOPSIS
    把 CQ500 颅脑 CT 数据集导入本项目的影像数据根目录。

.DESCRIPTION
    数据根目录（默认 legacy/ct-python/data，可用 -DataDir 覆盖）按 CT 服务与 Python 影像服务
    共同约定的布局组织：

        <data>/
          CQ500/CQ500_orig/CQ500CT<n> CQ500CT<n>/Unknown Study/CT Plain/result.nii.gz
          CQ500/CQ500_orig/reads.csv
          CQ500/CQ500_orig/prediction_probabilities.csv
          CT artifact annotation/output/CQ500-CT-<n>/artifact_mask.nii.gz

    - 病例列表（/api/cases、/api/ct/studies）按目录名 CQ500CT<n> 发现病例，目录里放 result.nii.gz，
      Python 影像服务可直接读取 NIfTI 体积。
    - reads.csv / prediction_probabilities.csv 用于给病例补充诊断分类与标注投票。
    - artifact_mask.nii.gz 作为金属伪影掩码，前端“伪影掩码”叠加依赖它。

    同一磁盘分区时使用硬链接（不额外占用空间），跨分区自动退化为复制。
    影像数据体积大，ct-data / data 目录已在 .gitignore 中，不会进入版本库。

.PARAMETER Source
    CQ500 源目录，默认自动探测 E:\Myriad Intelligence Hub\MyriadHub\data\ct\cq500。

.PARAMETER DataDir
    本项目影像数据根目录，默认 legacy/ct-python/data。

.PARAMETER Limit
    只导入前 N 个病例，0 表示全部。

.PARAMETER RelinkDatabase
    导入后把数据库里形如 /ct-data/... 的影像路径改写为当前 DataDir 下的真实路径
    （需要 psql 可用，连接参数见 -PgHost/-PgPort/-PgUser/-PgPassword/-PgDatabase）。

.PARAMETER SkipFixOrientation
    跳过轴序修正。源数据由上游脚本写出时把 (z, y, x) 数组当成了 (x, y, z)，
    层厚会被记到面内轴上（读出来是 30x512x512），必须转置回 512x512x30 才能
    正常显示。修正会断开硬链接、实际占用磁盘空间，重复执行会自动跳过已修正的文件。

.EXAMPLE
    pwsh -File scripts/import-cq500.ps1

.EXAMPLE
    pwsh -File scripts/import-cq500.ps1 -Limit 30 -RelinkDatabase
#>
[CmdletBinding()]
param(
    [string]$Source = '',
    [string]$DataDir = '',
    [int]$Limit = 0,
    [switch]$RelinkDatabase,
    [switch]$SkipFixOrientation,
    [string]$PgHost = '127.0.0.1',
    [int]$PgPort = 5432,
    [string]$PgUser = 'user',
    [string]$PgPassword = 'root',
    [string]$PgDatabase = 'clinical_db'
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot

if (-not $DataDir) { $DataDir = 'E:\ctdata' }

# Windows 下 SimpleITK 无法打开含中文的路径（项目目录名含中文），
# 因此影像根目录用 ASCII 目录联接指向仓库内的 legacy/ct-python/data。
$DataStore = Join-Path $root 'legacy\ct-python\data'
if ($DataDir -eq 'E:\ctdata' -and -not (Test-Path $DataDir)) {
    New-Item -ItemType Directory -Force -Path $DataStore | Out-Null
    New-Item -ItemType Junction -Path $DataDir -Target $DataStore | Out-Null
    Write-Host "已创建影像数据联接: $DataDir -> $DataStore"
}
$DataDir = [System.IO.Path]::GetFullPath($DataDir)

if (-not $Source) {
    foreach ($candidate in @(
        'E:\Myriad Intelligence Hub\MyriadHub\data\ct\cq500',
        (Join-Path $root '..\MyriadHub\data\ct\cq500')
    )) {
        if (Test-Path (Join-Path $candidate 'volumes')) { $Source = $candidate; break }
    }
}
if (-not $Source -or -not (Test-Path (Join-Path $Source 'volumes'))) {
    throw "找不到 CQ500 源数据（需要 <source>/volumes），请用 -Source 指定。"
}

$volumes = Join-Path $Source 'volumes'
$masks = Join-Path $Source 'masks'
$metadata = Join-Path $Source 'metadata'
$origRoot = Join-Path $DataDir 'CQ500\CQ500_orig'
$artifactRoot = Join-Path $DataDir 'CT artifact annotation\output'

Write-Host "源目录: $Source"
Write-Host "数据根: $DataDir"

# 硬链接优先，跨卷时复制
function Add-ImageFile([string]$From, [string]$To) {
    if (Test-Path $To) { Remove-Item $To -Force }
    $dir = Split-Path -Parent $To
    if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Path $dir -Force | Out-Null }
    try {
        New-Item -ItemType HardLink -Path $To -Target $From -ErrorAction Stop | Out-Null
        return 'link'
    } catch {
        Copy-Item $From $To -Force
        return 'copy'
    }
}

$files = Get-ChildItem $volumes -Filter 'CQ500-CT-*.nii.gz' | Sort-Object {
    [int]([regex]::Match($_.BaseName, 'CQ500-CT-(\d+)').Groups[1].Value)
}
if ($Limit -gt 0) { $files = $files | Select-Object -First $Limit }

$created = 0
$linked = 0
$copied = 0
foreach ($file in $files) {
    $number = [regex]::Match($file.Name, 'CQ500-CT-(\d+)').Groups[1].Value
    if (-not $number) { continue }
    # 目录名沿用原始 CQ500 DICOM 布局（数据库里已有记录的路径即此形态）
    $caseDir = Join-Path $origRoot ("CQ500CT{0} CQ500CT{0}\Unknown Study\CT Plain" -f $number)
    $result = Add-ImageFile $file.FullName (Join-Path $caseDir 'result.nii.gz')
    if ($result -eq 'link') { $linked++ } else { $copied++ }
    $created++

    $mask = Join-Path $masks $file.Name
    if (Test-Path $mask) {
        $maskTarget = Join-Path $artifactRoot ("CQ500-CT-{0}\artifact_mask.nii.gz" -f $number)
        Add-ImageFile $mask $maskTarget | Out-Null
    }
}

foreach ($csv in @('reads.csv', 'prediction_probabilities.csv')) {
    $from = Join-Path $metadata $csv
    if (Test-Path $from) {
        if (-not (Test-Path $origRoot)) { New-Item -ItemType Directory -Path $origRoot -Force | Out-Null }
        Copy-Item $from (Join-Path $origRoot $csv) -Force
    }
}

Write-Host ("导入完成: 病例 {0} 个（硬链接 {1}、复制 {2}）" -f $created, $linked, $copied)

if (-not $SkipFixOrientation) {
    $python = Join-Path $root 'ct-workbench\python-service\.venv-win\Scripts\python.exe'
    if (-not (Test-Path $python)) {
        $python = (Get-Command python -ErrorAction SilentlyContinue).Source
    }
    $fixer = Join-Path $PSScriptRoot 'fix-nifti-orientation.py'
    if (-not $python -or -not (Test-Path $fixer)) {
        Write-Warning '未找到 Python 或 fix-nifti-orientation.py，跳过轴序修正（切片会显示异常）。'
    } else {
        Write-Host '修正 NIfTI 轴序（30x512x512 -> 512x512x30），首次导入需要几分钟…'
        & $python $fixer $origRoot
        if ($LASTEXITCODE -ne 0) { throw '轴序修正失败，详见上方输出。' }
        if (Test-Path $artifactRoot) { & $python $fixer $artifactRoot }

        # 上游 masks 里混着训练集重采样后的掩码（层数与体积对不上），会叠错位置
        $pruner = Join-Path $PSScriptRoot 'prune-artifact-masks.py'
        if (Test-Path $pruner) {
            & $python $pruner $DataDir
        }
    }
}

if ($RelinkDatabase) {
    $psql = (Get-Command psql -ErrorAction SilentlyContinue).Source
    if (-not $psql) {
        $psql = 'D:\DeepSeek Harness\workspace\runtime\pgsql\bin\psql.exe'
    }
    if (-not (Test-Path $psql)) { throw '未找到 psql，无法改写数据库影像路径。' }

    $env:PGPASSWORD = $PgPassword
    # psql 从管道读入时按系统代码页解码，中文路径会报非法 UTF-8，故写成 UTF-8 文件再执行
    $sqlFile = Join-Path $env:TEMP ('cq500-relink-{0}.sql' -f $PID)
    $sqlRoot = $DataDir -replace '\\', '/'
    $legacyRoot = ($DataStore -replace '\\', '/')
    $sql = @"
SET client_encoding TO 'UTF8';
UPDATE dicom_file
   SET original_path = replace(replace(original_path, '/ct-data', '$sqlRoot'), '$legacyRoot', '$sqlRoot'),
       source_type = 'nifti'
 WHERE original_path LIKE '/ct-data/%' OR original_path LIKE '$legacyRoot/%';
UPDATE imaging_study
   SET study_path = replace(replace(study_path, '/ct-data', '$sqlRoot'), '$legacyRoot', '$sqlRoot'),
       source_type = 'nifti'
 WHERE study_path LIKE '/ct-data/%' OR study_path LIKE '$legacyRoot/%';
"@
    [System.IO.File]::WriteAllText($sqlFile, $sql, (New-Object System.Text.UTF8Encoding($false)))
    try {
        & $psql -h $PgHost -p $PgPort -U $PgUser -d $PgDatabase -f $sqlFile | Out-Host
    } finally {
        Remove-Item $sqlFile -Force -ErrorAction SilentlyContinue
    }
    Write-Host "数据库影像路径已改写为: $sqlRoot"
}