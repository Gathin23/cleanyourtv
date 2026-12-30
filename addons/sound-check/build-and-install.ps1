# Windows version of build-and-install.sh: build Sound Check, install it on the TV and open it.
#
# Usage: addons\sound-check\build-and-install.ps1 -TvHost 192.168.1.50
#        addons\sound-check\build-and-install.ps1 -TvHost 192.168.1.50 -SkipBuild   # the APK tools/docker-build.sh built
#        addons\sound-check\build-and-install.ps1 -TvHost 192.168.1.50 -Uninstall
param(
    [string]$TvHost = $env:TV_HOST,
    [switch]$Uninstall,
    [switch]$SkipBuild
)
$ErrorActionPreference = 'Stop'
if (-not $TvHost) { throw 'pass -TvHost <tv ip> or set $env:TV_HOST' }
$env:TV_HOST = $TvHost
$here = $PSScriptRoot
$tools = Join-Path (Split-Path (Split-Path $here -Parent) -Parent) 'tools'
$py = Join-Path $tools 'venv\Scripts\python.exe'
if (-not (Test-Path -LiteralPath $py)) { throw 'run: python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt' }
$pkg = 'io.github.betelheize.soundcheck'
$remote = '/data/local/tmp/soundcheck.apk'
# tv.py answers 0 for a command that reached the TV and failed there, so each step looks for the TV's own word.
function Tv([string]$cmd) {
    $out = @(& $py -I (Join-Path $tools 'tv.py') $cmd)
    if ($LASTEXITCODE) { throw "tv.py failed: $cmd" }
    $out
}

if ($Uninstall) {
    $out = @(Tv "pm uninstall $pkg")
    $out | Write-Host
    if (-not ($out | Where-Object { $_.Trim() -ceq 'Success' })) { throw 'pm uninstall failed' }
    Write-Host 'Removed: Sound Check changed nothing else on the TV.'
    exit 0
}

if (-not $SkipBuild) {
    Push-Location -LiteralPath $here
    try {
        & .\gradlew.bat assembleRelease -q
        if ($LASTEXITCODE) { throw 'build failed (JDK 17 and Android SDK 34 needed, or build in Docker: tools/docker-build.sh addons/sound-check, then -SkipBuild)' }
    } finally { Pop-Location }
}
$apk = Join-Path $here 'app\build\outputs\apk\release\app-release.apk'
if (-not (Test-Path -LiteralPath $apk)) { throw "no $apk; build it first (tools/docker-build.sh addons/sound-check)" }
& $py -I (Join-Path $tools 'b64push.py') $apk $remote | Out-Null
if ($LASTEXITCODE) { throw 'sending the APK failed' }
$out = @(Tv "pm install -r $remote; rm -f $remote")
$out | Write-Host
if (-not ($out | Where-Object { $_.Trim() -ceq 'Success' })) { throw 'pm install failed' }
$out = (Tv "am start -n $pkg/.SoundCheckActivity") -join "`n"
if ($out -match 'Error|Exception' -or $out -notmatch 'Starting:') { throw "it is installed but did not open: $out" }
Write-Host 'Installed and opened. Undo with: addons\sound-check\build-and-install.ps1 -Uninstall'
