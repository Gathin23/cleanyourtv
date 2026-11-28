# Build Tonal, install it on an Android TV over adb, and switch on what it needs (Windows).
#   .\install.ps1               build, install, grant the spectrum's audio permission, enable the background service
#   .\install.ps1 -Uninstall    switch the service off and remove the app
# Needs JDK 17+, the Android SDK (platform 34, build-tools 34.0.0) and adb already connected: adb connect <tv ip>
param([switch]$Uninstall)
$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$pkg = 'io.github.kondus00.tonal'
$svc = "$pkg/.FxService"

$current = (adb shell settings get secure enabled_accessibility_services).Trim()
if ($current -eq 'null') { $current = '' }
$rest = (($current -split ':') | Where-Object { $_ -and -not $_.StartsWith("$pkg/") }) -join ':'

if ($Uninstall) {
    adb shell settings put secure enabled_accessibility_services "`"$rest`""
    adb uninstall $pkg
    Write-Host 'Removed. The TV sounds as it came from the factory.'
    exit 0
}

.\gradlew.bat --console=plain assembleRelease
adb install -r app\build\outputs\apk\release\app-release.apk
adb shell pm grant $pkg android.permission.RECORD_AUDIO
adb shell "cmd appops set $pkg AUTO_START allow 2>/dev/null; cmd appops set $pkg APP_AUTO_START allow 2>/dev/null; appops write-settings 2>/dev/null; true"
$list = if ($rest) { "$rest`:$svc" } else { $svc }
adb shell settings put secure enabled_accessibility_services '""'
adb shell settings put secure enabled_accessibility_services "`"$list`""
adb shell settings put secure accessibility_enabled 1
Write-Host 'Installed. Open Tonal from the app grid.'
