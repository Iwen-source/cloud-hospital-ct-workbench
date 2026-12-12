<#
.SYNOPSIS
    把医院业务库（clinical_db）里已有的患者/检查/影像记录复制到 CT 工作台库（hospital_ct）。

.DESCRIPTION
    CT 工作台的“患者管理/登记”只读 hospital_ct，而医院端的数据在 clinical_db，
    两边种子数据不一致时会表现为“工作台患者列表几乎为空”。
    本脚本按主键 1:1 复制四张表（medical_record -> exam_order -> imaging_study -> dicom_file），
    已存在的行跳过，最后把影像路径改写到本项目的影像根目录。

    数据通过 psql 的 stdout/stdin 管道传输（\copy TO STDOUT -> COPY FROM STDIN），
    不落地临时文件，因此不受中文路径、权限或编码影响。仅用于开发/演示环境补齐数据，
    不修改 clinical_db。

.PARAMETER DataDir
    本项目影像根目录，默认 E:\ctdata（与 import-cq500.ps1 保持一致）。

.EXAMPLE
    pwsh -File scripts/seed-workbench-patients.ps1
#>
[CmdletBinding()]
param(
    [string]$PgHost = '127.0.0.1',
    [int]$PgPort = 5432,
    [string]$PgUser = 'user',
    [string]$PgPassword = 'root',
    [string]$SourceDatabase = 'clinical_db',
    [string]$TargetDatabase = 'hospital_ct',
    [string]$DataDir = 'E:\ctdata'
)

$ErrorActionPreference = 'Stop'
$env:PGPASSWORD = $PgPassword
$OutputEncoding = [System.Text.UTF8Encoding]::new($false)
[Console]::OutputEncoding = [System.Text.UTF8Encoding]::new($false)

$psql = (Get-Command psql -ErrorAction SilentlyContinue).Source
if (-not $psql) { $psql = 'D:\DeepSeek Harness\workspace\runtime\pgsql\bin\psql.exe' }
if (-not (Test-Path $psql)) { throw '未找到 psql。' }

$source = @('-h', $PgHost, '-p', "$PgPort", '-U', $PgUser, '-d', $SourceDatabase)
$target = @('-h', $PgHost, '-p', "$PgPort", '-U', $PgUser, '-d', $TargetDatabase)

$tables = @(
    @{ name = 'medical_record'; columns = 'record_id, appointment_id, patient_id, patient_name, doctor_id, doctor_name, chief_complaint, present_illness, past_history, diagnosis, ai_suggestion, status, created_at, updated_at' },
    @{ name = 'exam_order'; columns = 'exam_order_id, record_id, exam_item_id, item_name, exam_notes, status, ordered_at, result_summary' },
    @{ name = 'imaging_study'; columns = 'study_id, exam_order_id, patient_id, study_date, body_part, modality, status, study_description, study_path, source_type, file_path, created_at, updated_at' },
    @{ name = 'dicom_file'; columns = 'file_id, study_id, patient_id, original_path, file_size, sop_instance_uid, series_uid, series_description, instance_no, uploaded_at, source_type' }
)

$sqlRoot = $DataDir -replace '\\', '/'

function Invoke-Psql([string[]]$conn, [string]$sql) {
    $out = & $psql @conn -v ON_ERROR_STOP=1 -t -c $sql 2>&1
    if ($LASTEXITCODE -ne 0) { throw "psql 执行失败：$sql`n$out" }
    return ($out -join "`n").Trim()
}

foreach ($table in $tables) {
    $stg = "_seed_stg_$($table.name)"
    Invoke-Psql $target "DROP TABLE IF EXISTS $stg; CREATE TABLE $stg (LIKE $($table.name)); TRUNCATE $stg;" | Out-Null

    # 源库导出（stdout）直接喂给目标库的 COPY FROM STDIN，全程不落地文件
    & $psql @source -c "\copy (SELECT $($table.columns) FROM $($table.name)) TO STDOUT WITH (FORMAT csv)" |
        & $psql @target -v ON_ERROR_STOP=1 -c "COPY $stg ($($table.columns)) FROM STDIN WITH (FORMAT csv)" | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "复制 $($table.name) 失败" }

    $merged = Invoke-Psql $target "WITH ins AS (INSERT INTO $($table.name) ($($table.columns)) SELECT $($table.columns) FROM $stg ON CONFLICT DO NOTHING RETURNING 1) SELECT COUNT(*) FROM ins;"
    Invoke-Psql $target "DROP TABLE IF EXISTS $stg;" | Out-Null
    Write-Host "已合并 $($table.name)：新增 $merged 行"
}

# 影像路径改写为当前项目的影像根目录
$relink = @"
UPDATE imaging_study
SET study_path = replace(replace(study_path, '/ct-data', '$sqlRoot'), '/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data', '$sqlRoot')
WHERE study_path NOT LIKE '$sqlRoot%';
UPDATE dicom_file
SET original_path = replace(replace(original_path, '/ct-data', '$sqlRoot'), '/media/qiqi/P7000Z/WorkStation/bababoyi/CT_restruct/ct_data', '$sqlRoot')
WHERE original_path NOT LIKE '$sqlRoot%';
"@
Invoke-Psql $target $relink | Out-Null

# NIfTI 记录补全到实际体数据目录（源库只登记到病例根目录，体数据在其下 Unknown Study/CT Plain）
$niftiRows = Invoke-Psql $target "SELECT study_id || '|' || study_path FROM imaging_study WHERE source_type = 'nifti' AND study_path LIKE '$sqlRoot%';"
$fixed = 0
foreach ($line in ($niftiRows -split "`n" | Where-Object { $_ -match '\|' })) {
    $studyId, $path = $line -split '\|', 2
    $native = $path -replace '/', '\'
    $candidates = @("$native\Unknown Study\CT Plain", "$native\CT Plain", $native)
    $resolved = $candidates | Where-Object { Test-Path (Join-Path $_ 'result.nii.gz') -ErrorAction SilentlyContinue } | Select-Object -First 1
    if ($resolved -and ($resolved -ne $native)) {
        $sqlPath = ($resolved -replace '\\', '/').Replace("'", "''")
        Invoke-Psql $target "UPDATE imaging_study SET study_path = '$sqlPath', file_path = '$sqlPath' WHERE study_id = $studyId;" | Out-Null
        $fixed++
    }
}
Write-Host "已补全体数据路径 $fixed 条"

$patients = Invoke-Psql $target "SELECT COUNT(DISTINCT patient_id) FROM medical_record;"
$studies = Invoke-Psql $target "SELECT COUNT(*) FROM imaging_study WHERE study_path LIKE '$sqlRoot%';"
Write-Host ("完成：工作台库患者 {0} 人，影像记录 {1} 条指向 {2}" -f $patients, $studies, $sqlRoot)