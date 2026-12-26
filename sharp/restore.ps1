# Put the SHARP TV back the way it was: every disabled package on again, the original Home and screensaver.
# The Arabic launcher and the prayer app are disabled, not removed: install.ps1 -SkipBuild -Debloat brings all back.
# Usage: sharp\restore.ps1 [-TvHost <tv ip>] [-Yes]
param([string]$TvHost = $env:TV_HOST, [switch]$Yes)
$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot
. (Join-Path $PSScriptRoot 'common.ps1')
if (-not $Yes -and (Read-Host 'Bring back the original TV, with its ads? Type yes') -ne 'yes') { Write-Host 'Nothing was changed.'; exit 0 }

# Newest first, so that the last record replayed is the one that has the original Home.
foreach ($n in 4..1) {
    $global:LASTEXITCODE = 0
    & (Join-Path $repo 'tools\restore.ps1') -TvHost $env:TV_HOST (Join-Path $PSScriptRoot "lists\$n.txt")
    if ($LASTEXITCODE -ne 0) { throw "List $n was not fully restored. The Arabic launcher is still on: run this again." }
}
# 0.6 is what this TV had; tools\restore.ps1 writes 1.0 when it has no record for this address.
Invoke-Tv 'settings put global animator_duration_scale 0.6; settings put secure screensaver_components com.google.android.backdrop/.Backdrop; cmd notification disallow_listener com.gathin.tvhome.prayer/.PlayingApps; appops set com.gathin.tvhome.prayer SYSTEM_ALERT_WINDOW default' | Out-Null

# A record taken after a reinstall names the Arabic launcher as the old Home, so name the original one here.
Invoke-Tv 'pm enable com.google.android.tvlauncher; cmd package set-home-activity --user 0 com.google.android.tvlauncher/.MainActivity' | Out-Null
# Never leave the TV without a Home: ours goes off only after the original one answers.
$homeApp = Get-TvHome
if ($homeApp -notmatch '^com\.google\.android\.tvlauncher/') { throw "Home is $homeApp, not the original one. The Arabic launcher was left on." }
Invoke-Tv 'pm disable-user --user 0 com.gathin.tvhome' | Out-Null
Invoke-Tv 'pm disable-user --user 0 com.gathin.tvhome.prayer' | Out-Null
Invoke-Tv 'input keyevent HOME' | Out-Null
$off = Invoke-Tv 'pm list packages -d --user 0'
Write-Host 'DONE. The original Home is back. Still disabled:' -ForegroundColor Green
$off | ForEach-Object { "$_".Trim() } | Where-Object { $_ }
