# Windows version of setup.sh: make Overhead the TV's screensaver, and set where it looks, how far, its style, units,
# HUD corners, centre mark, trails, text sizes and the runway-in-use line and the busy places, and how long the TV waits before it starts. Only what you pass is changed; the rest of settings.txt on the
# TV stays as it is. Install the app first with build-and-install.ps1.
#
# Usage: addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Lat 51.4700 -Lon -0.4543       # centre of the map
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -RadiusKm 40 -Style chart -Units metric
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Hud diagonal                     # card and clock top right and bottom left
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -CentreMark off                  # no centre dot and compass
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Trail full                      # each plane's whole path
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -ClockSize 150 -CardSize 130 -LabelSize 115   # bigger text
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -RunwayInfo on -RunwayAirport BUD   # Budapest's runway in use
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -BusyPlaces on                   # busy airports while your sky is empty
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -IdleMinutes 10                 # start it after 10 idle minutes
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Start                          # and show it now
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Lat 51.4700 -Lon -0.4543 -SettingsOnly
#                                              # settings.txt only: the TV keeps its screensaver and its timeout
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Defaults                       # settings back to the defaults; the screensaver stays
#        addons\overhead\setup.ps1 -TvHost 192.168.1.50 -Off                            # previous screensaver and timeout back
#
# -Style: radar, minimal, dusk, retro, chart or aurora. -Units: aviation (ft, kt) or metric (m, km/h). -Hud: rotate (all four corners, in turn) or diagonal (top right and bottom left only). -CentreMark: auto (only at an airport), on or off. -RadiusKm: 5 to
# 125, the distance from the centre to the left and right edge of the screen. -Trail: short (about 90 s), 30s, 60s, 120s, 300s,
# 2km, 5km, 10km, 20km, 40km or full (the whole path). -ClockSize, -CardSize, -LabelSize: 100, 115, 130, 150, 175 or 200 (percent).
# -RunwayInfo: off or on (the runway in use, under the plane count). -RunwayAirport: auto (the airport nearest the centre)
# or an IATA (BUD) or ICAO (LHBP) code. -BusyPlaces: off or on (visit busy airports while nothing is in the air at home).
param(
    [string]$Lat = $env:LAT,
    [string]$Lon = $env:LON,
    [string]$RadiusKm = $env:RADIUS_KM,
    [string]$Style = $env:STYLE,
    [string]$Units = $env:UNITS,
    [string]$Hud = $env:HUD,
    [string]$CentreMark = $env:CENTRE_MARK,
    [string]$Trail = $env:TRAIL,
    [string]$ClockSize = $env:CLOCK_SIZE,
    [string]$CardSize = $env:CARD_SIZE,
    [string]$LabelSize = $env:LABEL_SIZE,
    [string]$RunwayInfo = $env:RUNWAY_INFO,
    [string]$RunwayAirport = $env:RUNWAY_AIRPORT,
    [string]$BusyPlaces = $env:BUSY_PLACES,
    [int]$IdleMinutes = $env:IDLE_MINUTES,
    [switch]$Start = [bool]$env:START,
    [switch]$SettingsOnly,
    [switch]$Defaults,
    [switch]$Off,
    [string]$TvHost = $env:TV_HOST
)
$ErrorActionPreference = 'Stop'
if (-not $TvHost) { throw 'pass -TvHost <tv ip> or set $env:TV_HOST' }
$env:TV_HOST = $TvHost
Set-Location (Join-Path (Split-Path (Split-Path $PSScriptRoot -Parent) -Parent) 'tools')
$py = 'venv\Scripts\python.exe'
if (-not (Test-Path $py)) { throw 'run: python -m venv tools\venv; tools\venv\Scripts\python.exe -m pip install -r tools\requirements.txt' }
$pkg = 'com.gathin.overhead'
$dream = "$pkg/.OverheadDream"
$uri = "content://$pkg.files"
$tmp = '/data/local/tmp/cyt-overhead.txt'
# The screensaver and screen-off timeout the TV had before the first run, so -Off can put them back.
$before = '/data/local/tmp/cyt-overhead-before'
function Tv([string]$cmd) { & $py -I tv.py $cmd; if ($LASTEXITCODE) { throw "tv.py failed: $cmd" } }
$inv = [System.Globalization.CultureInfo]::InvariantCulture

# Checked before anything reaches the TV.
if ($IdleMinutes -lt 0 -or $IdleMinutes -gt 1440) { throw "-IdleMinutes takes 0 to 1440 (0 keeps the TV's own idle timeout)" }
$num = '^[-+]?[0-9]{1,3}(\.[0-9]{1,8})?$'
if ($Lat -or $Lon) {
    if (-not ($Lat -and $Lon)) { throw 'give -Lat and -Lon together' }
    if ($Lat -notmatch $num -or [math]::Abs([double]::Parse($Lat, $inv)) -gt 85) { throw '-Lat takes -85 to 85 in decimal degrees, e.g. 51.4700' }
    if ($Lon -notmatch $num -or [math]::Abs([double]::Parse($Lon, $inv)) -gt 180) { throw '-Lon takes -180 to 180 in decimal degrees, e.g. -0.4543' }
}
if ($RadiusKm) {
    if ($RadiusKm -notmatch '^[0-9]{1,3}$' -or [int]$RadiusKm -lt 5 -or [int]$RadiusKm -gt 125) { throw '-RadiusKm takes 5 to 125' }
    $RadiusKm = [string][int]$RadiusKm
}
if ($Style -and $Style -cnotin @('radar', 'minimal', 'dusk', 'retro', 'chart', 'aurora')) { throw '-Style takes radar, minimal, dusk, retro, chart or aurora' }
if ($Units -and $Units -cnotin @('aviation', 'metric')) { throw '-Units takes aviation or metric' }
if ($Hud -and $Hud -cnotin @('rotate', 'diagonal')) { throw '-Hud takes rotate or diagonal' }
if ($CentreMark -and $CentreMark -cnotin @('auto', 'on', 'off')) { throw '-CentreMark takes auto, on or off' }
if ($Trail -and $Trail -cnotin @('short', '30s', '60s', '120s', '300s', '2km', '5km', '10km', '20km', '40km', 'full')) {
    throw '-Trail takes short, 30s, 60s, 120s, 300s, 2km, 5km, 10km, 20km, 40km or full'
}
$sizes = @('100', '115', '130', '150', '175', '200')
if ($ClockSize -and $ClockSize -cnotin $sizes) { throw '-ClockSize takes 100, 115, 130, 150, 175 or 200' }
if ($CardSize -and $CardSize -cnotin $sizes) { throw '-CardSize takes 100, 115, 130, 150, 175 or 200' }
if ($LabelSize -and $LabelSize -cnotin $sizes) { throw '-LabelSize takes 100, 115, 130, 150, 175 or 200' }
if ($RunwayInfo -and $RunwayInfo -cnotin @('off', 'on')) { throw '-RunwayInfo takes off or on' }
if ($BusyPlaces -and $BusyPlaces -cnotin @('off', 'on')) { throw '-BusyPlaces takes off or on' }
if ($RunwayAirport -and $RunwayAirport -notmatch '^[A-Za-z]{3,4}$') { throw '-RunwayAirport takes auto, or an IATA (BUD) or ICAO (LHBP) code' }
$given = "$Lat$Lon$RadiusKm$Style$Units$Hud$CentreMark$Trail$ClockSize$CardSize$LabelSize$RunwayInfo$RunwayAirport$BusyPlaces"
if ($Off -and $given) { throw '-Off changes no settings; run without it' }
if (-not ((Tv "pm path $pkg; true") -match 'package:')) { throw 'Overhead is not on the TV: run addons\overhead\build-and-install.ps1 first' }

if ($Off) {
    Tv "if [ -f $before ]; then { read c; read e; read t; } < $before; if [ `"`$c`" = null ]; then settings delete secure screensaver_components >/dev/null; else settings put secure screensaver_components `"`$c`"; fi; [ `"`$e`" = null ] || settings put secure screensaver_enabled `"`$e`"; case `"`$t`" in ''|null) ;; *) settings put system screen_off_timeout `"`$t`";; esac; rm -f $before; else case `"`$(settings get secure screensaver_components)`" in $pkg/*) settings delete secure screensaver_components >/dev/null; echo no saved screensaver: Overhead switched off;; esac; fi; echo screensaver: `$(settings get secure screensaver_components)"
    exit 0
}

if ($Defaults) {
    Tv "content delete --uri $uri/settings.txt" | Out-Null
    Write-Host 'settings: the built-in defaults'
}

if ($given) {
    # Merge with what the TV has: keep every key that was not passed.
    $current = @{}
    foreach ($line in @(Tv "content read --uri $uri/settings.txt 2>/dev/null; true")) {
        if ($line -match '^(lat|lon|radius_km|style|units|hud|centre_mark|trail|clock_size|card_size|label_size|runway_info|runway_airport|busy_places|auto_location)=([A-Za-z0-9.+-]+)') { $current[$Matches[1]] = $Matches[2] }
    }
    $new = [ordered]@{ lat = $Lat; lon = $Lon; radius_km = $RadiusKm; style = $Style; units = $Units; hud = $Hud; centre_mark = $CentreMark
        trail = $Trail; clock_size = $ClockSize; card_size = $CardSize; label_size = $LabelSize
        runway_info = $RunwayInfo; runway_airport = $RunwayAirport; busy_places = $BusyPlaces; auto_location = $null }
    $text = ''
    foreach ($key in @($new.Keys)) {
        $v = if ($new[$key]) { $new[$key] } else { $current[$key] }
        if ($v) { $text += "$key=$v\n" }
    }
    # Every value is checked above or read back filtered to [A-Za-z0-9.+-], so it is safe inside printf '...'.
    Tv "printf '$text' > $tmp; content write --uri $uri/settings.txt < $tmp; rm -f $tmp" | Out-Null
}

if ($Defaults) {
    if ($IdleMinutes) { Write-Warning '-Defaults: -IdleMinutes left as the TV has it' }
} elseif (-not $SettingsOnly) {
    Tv "[ -f $before ] || { settings get secure screensaver_components; settings get secure screensaver_enabled; settings get system screen_off_timeout; } > $before; settings put secure screensaver_components $dream; settings put secure screensaver_enabled 1" | Out-Null
    if ($IdleMinutes) { Tv "settings put system screen_off_timeout $($IdleMinutes * 60000)" | Out-Null }
} elseif ($IdleMinutes) {
    Write-Warning '-SettingsOnly: -IdleMinutes left as the TV has it'
}
Write-Host 'On the TV now:'
Tv "s=`$(content read --uri $uri/settings.txt 2>/dev/null); echo `"`${s:-(the built-in defaults)}`" | sed 's/^/  /'; echo `"  screensaver: `$(settings get secure screensaver_components)`"; echo `"  screen_off_timeout: `$(( `$(settings get system screen_off_timeout) / 60000 )) min`""
if ($Defaults) {
    Write-Host "The TV's screensaver is unchanged."
} elseif ($SettingsOnly) {
    Write-Host "Settings saved; the TV's screensaver is unchanged. Open Overhead from Home to see it."
} else {
    Write-Host 'Screensaver: Overhead. Undo with: addons\overhead\setup.ps1 -Off'
    if ($Start) { Tv 'am start -n com.android.systemui/.Somnambulator >/dev/null; sleep 3; dumpsys dreams | grep mCurrentDreamName' }
}
