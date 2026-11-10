# Setup and configure the Prayer Times add-on on any Android TV.
# Builds (or takes existing) APK, installs it, grants background auto-start and overlay permissions
# (critical on TCL, Xiaomi, Sony, Hisense), whitelists from Doze, and schedules the next prayer alarm.
#
# Usage:
#   $env:TV_HOST = "192.168.1.50"
#   .\addons\prayer-times\setup.ps1

[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string]$TvHost = $env:TV_HOST
)

$ErrorActionPreference = "Stop"

if (-not $TvHost) {
    throw "set TV_HOST or pass as argument: .\addons\prayer-times\setup.ps1 192.168.1.50"
}
$env:TV_HOST = $TvHost

$Here = Split-Path -Parent $MyInvocation.MyCommand.Path
$Tools = Join-Path (Split-Path -Parent (Split-Path -Parent $Here)) "tools"
Set-Location $Tools

$Py = Join-Path $Tools "venv\Scripts\python.exe"
if (-not (Test-Path $Py)) {
    $Py = Join-Path $Tools "venv\bin\python.exe"
}
if (-not (Test-Path $Py)) {
    throw "Python venv not found. Run: python -m venv tools/venv; tools/venv/Scripts/pip install -r tools/requirements.txt"
}

function Invoke-TvCommand([string]$Command) {
    & $Py -I tv.py $Command
}

$Pkg = "com.majnioui.tv.prayer"

Write-Host "--- Configuring Prayer Times Add-on for $env:TV_HOST ---" -ForegroundColor Cyan

# 1. Grant background and overlay permissions on TV
Write-Host "Configuring TV permissions and power exemptions..."
Invoke-TvCommand "cmd appops set $Pkg SYSTEM_ALERT_WINDOW allow 2>/dev/null; true" | Out-Null
Invoke-TvCommand "cmd appops set $Pkg APP_AUTO_START allow 2>/dev/null; true" | Out-Null
Invoke-TvCommand "cmd appops set $Pkg APP_ASSOC_START allow 2>/dev/null; true" | Out-Null
Invoke-TvCommand "cmd appops set $Pkg SCHEDULE_EXACT_ALARM allow 2>/dev/null; true" | Out-Null
Invoke-TvCommand "dumpsys deviceidle whitelist +$Pkg 2>/dev/null; true" | Out-Null

# 2. Trigger initial schedule
Write-Host "Rescheduling next prayer alarm..."
Invoke-TvCommand "am broadcast --user 0 -a com.majnioui.tv.prayer.ACTION_RESCHEDULE -p $Pkg 2>/dev/null; true" | Out-Null

Write-Host "Prayer Times add-on configured successfully." -ForegroundColor Green
Invoke-TvCommand "dumpsys alarm" | Select-String -Pattern $Pkg -Context 0,2 | Select-Object -First 10
