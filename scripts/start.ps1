<#
  Cloud Hospital + CT Workbench / 一键启动（Windows PowerShell）

  用法：
    .\scripts\start.ps1               # 启动全部组件
    .\scripts\start.ps1 -Only infra   # 只起 Postgres/Redis/Nacos/Sentinel
    .\scripts\start.ps1 -Only hospital# 只起医院后端 + 前端
    .\scripts\start.ps1 -Only ct      # 只起 CT 工作台（后端 8098 + 前端 5173）

  依赖：Docker Desktop（已启动）、JDK 17、Node 18+、Python 3.10+
#>
[CmdletBinding()]
param(
    [ValidateSet('all', 'infra', 'python', 'hospital', 'ct', 'web')]
    [string]$Only = 'all'
)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$LogDir = Join-Path $Root 'logs'
$Backend = Join-Path $Root 'hospital-platform\backend'
$CtRoot = Join-Path $Root 'ct-workbench'

# 本机原生运行时（PostgreSQL / Redis / Nacos）；Docker 容器与本机端口冲突时使用
$Runtime = if ($env:CT_RUNTIME_DIR) { $env:CT_RUNTIME_DIR } else { 'D:\DeepSeek Harness\workspace\runtime' }
# Windows 保留端口段包含 9848（Nacos 2.x 的 gRPC 端口），因此 Nacos 主端口用 8548
$NacosPort = if ($env:CT_NACOS_PORT) { [int]$env:CT_NACOS_PORT } else { 8548 }

# 影像数据真实存放目录（仓库内、不入库）
$DataStore = Join-Path $Root 'legacy\ct-python\data'
# Windows 下 SimpleITK 无法打开含中文的路径，而项目目录名含中文，
# 因此对外统一使用 ASCII 目录联接（Junction）指向数据目录。
$DataDir = 'E:\ctdata'
if (-not (Test-Path $DataDir)) {
    New-Item -ItemType Directory -Force -Path $DataStore | Out-Null
    try {
        New-Item -ItemType Junction -Path $DataDir -Target $DataStore -ErrorAction Stop | Out-Null
        Write-Step "已创建影像数据联接 $DataDir -> $DataStore"
    } catch {
        Write-Warning "创建目录联接 $DataDir 失败：$($_.Exception.Message)"
    }
}

New-Item -ItemType Directory -Force -Path $LogDir | Out-Null

function Write-Step($Message) { Write-Host "[start] $Message" -ForegroundColor Cyan }

function Test-Port([int]$Port) {
    return [bool](Get-NetTCPConnection -LocalPort $Port -State Listen -ErrorAction SilentlyContinue)
}

function Wait-Port([int]$Port, [int]$TimeoutSec = 180, [string]$Name = 'service') {
    $deadline = (Get-Date).AddSeconds($TimeoutSec)
    while ((Get-Date) -lt $deadline) {
        if (Test-NetConnection -ComputerName 127.0.0.1 -Port $Port -InformationLevel Quiet -WarningAction SilentlyContinue) {
            Write-Step "$Name ready on port $Port"
            return $true
        }
        Start-Sleep -Seconds 2
    }
    Write-Warning "$Name 在 $TimeoutSec 秒内未监听 $Port，请查看 $LogDir 下的日志"
    return $false
}

function Start-JavaService([string]$Name, [string]$Jar, [string]$WorkDir, [hashtable]$Env = @{}) {
    $log = Join-Path $LogDir "$Name.log"
    $saved = @{}
    foreach ($k in $Env.Keys) { $saved[$k] = [Environment]::GetEnvironmentVariable($k); [Environment]::SetEnvironmentVariable($k, $Env[$k]) }
    try {
        $p = Start-Process -FilePath 'java' -ArgumentList @('-jar', $Jar) -WorkingDirectory $WorkDir `
            -RedirectStandardOutput $log -RedirectStandardError "$log.err" -PassThru -WindowStyle Hidden
    }
    finally {
        foreach ($k in $saved.Keys) { [Environment]::SetEnvironmentVariable($k, $saved[$k]) }
    }
    Write-Step "启动 $Name (PID $($p.Id)) -> $log"
    return $p
}

function Start-Infra {
    # 优先使用本机原生 PG / Redis / Nacos（端口已被占用说明已在运行）
    if (Test-Port 5432) { Write-Step 'PostgreSQL 已在运行 (5432)' }
    elseif (Test-Path (Join-Path $Runtime 'pgsql\bin\pg_ctl.exe')) {
        & (Join-Path $Runtime 'pgsql\bin\pg_ctl.exe') -D (Join-Path $Runtime 'pgdata') -l (Join-Path $Runtime 'pg.log') start | Out-Host
        Wait-Port 5432 60 'postgres' | Out-Null
    } else { Write-Warning '未找到本机 PostgreSQL，请启动 Docker Desktop 后执行：docker compose up -d postgres' }

    if (Test-Port 6379) { Write-Step 'Redis 已在运行 (6379)' }
    elseif (Test-Path (Join-Path $Runtime 'redis\redis-server.exe')) {
        Start-Process -FilePath (Join-Path $Runtime 'redis\redis-server.exe') `
            -ArgumentList '--port', '6379', '--bind', '127.0.0.1', '--requirepass', '123456', '--appendonly', 'no' `
            -WorkingDirectory (Join-Path $Runtime 'redis') -WindowStyle Hidden | Out-Null
        Wait-Port 6379 30 'redis' | Out-Null
    } else { Write-Warning '未找到本机 Redis' }

    if (Test-Port $NacosPort) { Write-Step "Nacos 已在运行 ($NacosPort)" }
    elseif (Test-Path (Join-Path $Runtime 'nacos\bin\startup.cmd')) {
        Write-Step "启动 Nacos（$NacosPort）"
        Start-Process -FilePath 'cmd.exe' -ArgumentList '/c', "`"$(Join-Path $Runtime 'nacos\bin\startup.cmd')`" -m standalone" `
            -WorkingDirectory (Join-Path $Runtime 'nacos\bin') -WindowStyle Hidden `
            -RedirectStandardOutput (Join-Path $LogDir 'nacos.log') -RedirectStandardError (Join-Path $LogDir 'nacos.log.err') | Out-Null
        Wait-Port $NacosPort 120 'nacos' | Out-Null
    } else { Write-Warning "未找到本机 Nacos，医院后端将无法通过网关互访" }

    # Sentinel 控制台（可选，仅监控）
    if (-not (Test-Port 9090)) {
        try {
            docker start hospital-sentinel 2>$null | Out-Null
            if (-not (Test-Port 9090)) {
                docker run -d --name hospital-sentinel -p 9090:8858 bladex/sentinel-dashboard:1.8.7 | Out-Null
            }
            Wait-Port 9090 60 'sentinel' | Out-Null
        } catch { Write-Warning "Sentinel 控制台未启动：$($_.Exception.Message)" }
    } else { Write-Step 'Sentinel 控制台已在运行 (9090)' }
}

function Start-Python {
    $py = Join-Path $CtRoot 'python-service'
    $venv = Join-Path $py '.venv-win'
    if (-not (Test-Path $venv)) {
        Write-Step '创建 Python 虚拟环境（首次约 1-3 分钟）'
        python -m venv $venv
        & "$venv\Scripts\python.exe" -m pip install -r (Join-Path $py 'requirements.txt') -q
    }
    $log = Join-Path $LogDir 'ct-python.log'
    $env:CT_REBUILD_DATA_ROOT = $DataDir
    $env:CT_REBUILD_PROJECT_ROOT = $CtRoot
    $env:PYTHONPATH = Join-Path $py 'src'
    $p = Start-Process -FilePath "$venv\Scripts\python.exe" `
        -ArgumentList @('-m', 'uvicorn', 'ct_rebuild_service.main:app', '--host', '127.0.0.1', '--port', '8018') `
        -WorkingDirectory $py -RedirectStandardOutput $log -RedirectStandardError "$log.err" -PassThru -WindowStyle Hidden
    Write-Step "启动 Python 影像服务 (PID $($p.Id)) -> $log"
    Wait-Port 8018 90 'python-imaging' | Out-Null
}

function Start-Hospital {
    $common = @{
        SPRING_DATASOURCE_USERNAME = 'user'
        SPRING_DATASOURCE_PASSWORD = 'root'
        SPRING_DATA_REDIS_PASSWORD = '123456'
        SPRING_CLOUD_NACOS_DISCOVERY_SERVER_ADDR = "localhost:$NacosPort"
    }
    Start-JavaService 'hospital-auth' (Join-Path $Backend 'auth-service\target\auth-service-1.0-SNAPSHOT.jar') $Backend $common | Out-Null
    Start-JavaService 'hospital-appointment' (Join-Path $Backend 'appointment-service\target\appointment-service-1.0-SNAPSHOT.jar') $Backend $common | Out-Null
    Start-JavaService 'hospital-clinical' (Join-Path $Backend 'clinical-service\target\clinical-service-1.0-SNAPSHOT.jar') $Backend $common | Out-Null
    $ctEnv = @{}
    foreach ($k in $common.Keys) { $ctEnv[$k] = $common[$k] }
    $ctEnv['CT_DATA_PATH'] = $DataDir
    $ctEnv['CT_PYTHON_SERVICE_URL'] = 'http://127.0.0.1:8018'
    Start-JavaService 'hospital-ct' (Join-Path $Backend 'ct-service\target\ct-service-1.0-SNAPSHOT.jar') $Backend $ctEnv | Out-Null
    # 网关的 ct-python 路由默认指向容器内的 host.docker.internal，本机直跑需显式改为 127.0.0.1
    $gwEnv = @{}
    foreach ($k in $common.Keys) { $gwEnv[$k] = $common[$k] }
    $gwEnv['CT_PYTHON_SERVICE_URL'] = 'http://127.0.0.1:8018'
    Start-JavaService 'hospital-gateway' (Join-Path $Backend 'gateway-service\target\gateway-service-1.0-SNAPSHOT.jar') $Backend $gwEnv | Out-Null
    foreach ($pair in @(@(8089, 'auth'), @(8082, 'appointment'), @(8083, 'clinical'), @(8088, 'ct-service'), @(8080, 'gateway'))) {
        Wait-Port $pair[0] 240 $pair[1] | Out-Null
    }
}

function Start-Ct {
    $jar = Join-Path $CtRoot 'backend\target\ct-rebuild-backend-0.1.0.jar'
    $env = @{
        SERVER_PORT = '8098'
        CT_DATA_PATH = $DataDir
        CT_PYTHON_SERVICE_URL = 'http://127.0.0.1:8018'
        CT_AUTH_ENABLED = 'false'
    }
    Start-JavaService 'ct-workbench-backend' $jar (Join-Path $CtRoot 'backend') $env | Out-Null
    Wait-Port 8098 180 'ct-workbench-backend' | Out-Null
}

function Start-Web {
    Start-Process -FilePath 'npm' -ArgumentList @('run', 'dev') -WorkingDirectory (Join-Path $Root 'hospital-platform\frontend') `
        -RedirectStandardOutput (Join-Path $LogDir 'hospital-web.log') -RedirectStandardError (Join-Path $LogDir 'hospital-web.log.err') -WindowStyle Hidden | Out-Null
    Write-Step '启动医院前端 http://127.0.0.1:3000'

    $env:VITE_CT_BACKEND_URL = 'http://127.0.0.1:8098'
    Start-Process -FilePath 'npm' -ArgumentList @('run', 'dev') -WorkingDirectory (Join-Path $CtRoot 'frontend') `
        -RedirectStandardOutput (Join-Path $LogDir 'ct-web.log') -RedirectStandardError (Join-Path $LogDir 'ct-web.log.err') -WindowStyle Hidden | Out-Null
    Write-Step '启动 CT 工作台前端 http://127.0.0.1:5173'
}

switch ($Only) {
    'infra' { Start-Infra }
    'python' { Start-Python }
    'hospital' { Start-Hospital }
    'ct' { Start-Ct }
    'web' { Start-Web }
    'all' { Start-Infra; Start-Python; Start-Hospital; Start-Ct; Start-Web }
}

Write-Step "完成。日志目录：$LogDir"
Write-Host @"
  医院前端   http://127.0.0.1:3000
  网关       http://127.0.0.1:8080
  CT 工作台  http://127.0.0.1:5173  (后端 8098)
  影像服务   http://127.0.0.1:8018/api/health
  Nacos      http://127.0.0.1:8548/nacos   (账号 nacos / nacos)
"@