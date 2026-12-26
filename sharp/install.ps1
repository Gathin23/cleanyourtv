# Build the prayer app and the launcher, and install both on the SHARP TV, with their permissions and screensaver.
# Usage: sharp\install.ps1 [-TvHost <tv ip>] [-SkipBuild] [-Debloat]
#   -SkipBuild  install the two APKs that are already built
#   -Debloat    also disable the packages in sharp\lists again (after a full restore)
param([string]$TvHost = $env:TV_HOST, [switch]$SkipBuild, [switch]$Debloat)
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'common.ps1')
$apk = Join-Path $repo 'companion\app\build\outputs\apk\release\app-release.apk'

if ($SkipBuild) { $env:SKIP_BUILD = '1' } else {
    Remove-Item Env:SKIP_BUILD -ErrorAction SilentlyContinue
    if (-not $env:JAVA_HOME) {
        $jdk = Get-ChildItem 'C:\Program Files\Microsoft' -Directory -Filter 'jdk-17*' -ErrorAction SilentlyContinue | Select-Object -Last 1
        if (-not $jdk) { throw 'JDK 17 was not found. Install it or set JAVA_HOME. Nothing was sent to the TV.' }
        $env:JAVA_HOME = $jdk.FullName
    }
    if (-not $env:ANDROID_HOME) { $env:ANDROID_HOME = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    Push-Location (Join-Path $repo 'companion')
    try { .\gradlew.bat --console=plain assembleRelease testReleaseUnitTest } finally { Pop-Location }
    if ($LASTEXITCODE -ne 0) { throw 'The prayer app was not built. Nothing was sent to the TV.' }
}
if (-not (Test-Path -LiteralPath $apk)) { throw 'The prayer app has not been built yet: run without -SkipBuild.' }

# The prayer app first: it defines the permission the launcher asks for.
& $py -I (Join-Path $repo 'tools\b64push.py') $apk /data/local/tmp/prayer.apk | Out-Null
if ($LASTEXITCODE -ne 0) { throw 'The prayer app was not copied to the TV.' }
$answer = Invoke-Tv 'pm install -r /data/local/tmp/prayer.apk; rm -f /data/local/tmp/prayer.apk'
if ("$answer" -notmatch 'Success') { throw "The TV refused the prayer app: $answer" }
# Both may be disabled by restore.ps1.
Invoke-Tv 'pm enable com.gathin.tvhome.prayer; pm list packages com.gathin.tvhome | grep -qx package:com.gathin.tvhome && pm enable com.gathin.tvhome; true' | Out-Null
Invoke-Tv 'appops set com.gathin.tvhome.prayer SYSTEM_ALERT_WINDOW allow; cmd notification allow_listener com.gathin.tvhome.prayer/.PlayingApps' | Out-Null

& (Join-Path $repo 'launcher\build-and-install.ps1') -TvHost $env:TV_HOST
$homeApp = Get-TvHome
if ($homeApp -notmatch '^com\.gathin\.tvhome/') { throw "Home is $homeApp, not the Arabic launcher. The screensaver was not changed." }
Invoke-Tv 'settings put secure screensaver_components com.gathin.tvhome/.ClockDream' | Out-Null

if ($Debloat) {
    foreach ($n in 1..4) {
        $global:LASTEXITCODE = 0
        & (Join-Path $repo 'tools\disable.ps1') -TvHost $env:TV_HOST (Join-Path $PSScriptRoot "lists\$n.txt")
        if ($LASTEXITCODE -ne 0) { throw "List $n was not fully disabled. Run this again." }
    }
}

$check = "$(Invoke-Tv 'dumpsys package com.gathin.tvhome.prayer | grep versionName; appops get com.gathin.tvhome.prayer SYSTEM_ALERT_WINDOW; settings get secure enabled_notification_listeners; settings get secure screensaver_components')"
foreach ($want in 'versionName', 'SYSTEM_ALERT_WINDOW: allow', 'tvhome.prayer/', 'com.gathin.tvhome/.ClockDream') {
    if (-not $check.Contains($want)) { throw "Installed, but this is missing on the TV: $want" }
}
Write-Host 'DONE. Press Home on the remote.' -ForegroundColor Green
