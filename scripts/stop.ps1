<#
  Cloud Hospital + CT Workbench / 一键停止（Windows PowerShell）
  按端口回收本次启动的进程，并停止基础设施容器。
#>
[CmdletBinding()]
param([switch]$KeepInfra)

$ErrorActionPreference = 'Stop'
$Root = Split-Path -Parent $PSScriptRoot
$Backend = Join-Path $Root 'hospital-platform\backend'

$ports = @(3000, 5173, 8018, 8080, 8082, 8083, 8088, 8089, 8098)
foreach ($port in $ports) {
    $conns = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    foreach ($procId in ($conns | Select-Object -ExpandProperty OwningProcess -Unique)) {
        try { Stop-Process -Id $procId -Force -ErrorAction Stop; Write-Host "[stop] 结束端口 $port 上的进程 $procId" }
        catch { Write-Warning "无法结束进程 $procId（端口 $port）：$($_.Exception.Message)" }
    }
}

if (-not $KeepInfra) {
    Push-Location $Backend
    try { docker compose stop postgres redis nacos sentinel-dashboard | Out-Host } finally { Pop-Location }
}
Write-Host '[stop] 完成'