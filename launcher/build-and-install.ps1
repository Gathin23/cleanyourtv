# Windows version of build-and-install.sh: build the launcher APK and install it on the TV as the
# default home screen. Uses Android Studio's bundled JDK and the default SDK location unless
# JAVA_HOME / ANDROID_HOME are set.
#
# Usage: launcher\build-and-install.ps1 -TvHost 192.168.1.50 [-StockLauncher <package>|none]
#        The stock launcher is detected from the TV when -StockLauncher is not given.
#        [-InputKeyService]   remote's Input button opens the input switcher (Google TV), plus config.xml
#                             input_key_keycodes and app_keys; re-pass on every install
#        [-HomeKeyService]    remotes whose Home button sends KEYCODE_ALL_APPS (Xiaomi sticks)
#        [-RestoreKeyServices] grants WRITE_SECURE_SETTINGS for restore_key_services (helpers back after a force stop); revoked without it
#        [-LauncherApplicationId <pkg>] builds the APK under that applicationId, for firmware that only hands HOME
#                             to a launcher installed under a name on its allowlist (Xiaomi China sets on
#                             Android 14 want com.ts.launcher; docs/devices/xiaomi-mitv-mftr0-hyperos3.md).
#                             Omitted, app\build.gradle's default is used and nothing changes.
#        [-BootListing]       builds the do-nothing BootListing receiver enabled, so Hisense's Launch Management
#                             lists the launcher and it can be switched on there (songshan, Android 11; #3304)
param(
    [string]$TvHost = $env:TV_HOST,
    [string]$StockLauncher = '',
    [switch]$InputKeyService,
    [switch]$HomeKeyService,
    [switch]$RestoreKeyServices,
    [string]$LauncherApplicationId = $env:LAUNCHER_APPLICATION_ID,
    [switch]$BootListing = ($env:BOOT_LISTING -eq '1')
)
$ErrorActionPreference = 'Stop'
# Pipe plain UTF-8 to native commands; the default here prepends a BOM that corrupts the first command.
$OutputEncoding = New-Object System.Text.UTF8Encoding $false
if (-not $TvHost) { throw 'pass -TvHost <tv ip> or set $env:TV_HOST' }
$env:TV_HOST = $TvHost
Set-Location $PSScriptRoot

# Timestamped progress lines: a first build can sit for minutes while Gradle downloads its distribution
# and dependencies, so each step says when it starts and how long the previous one took (#4860).
$script:StartedAt = Get-Date
$script:LastPhaseAt = $script:StartedAt
function Say([string]$Message) {
    $now = Get-Date
    $span = $now - $script:LastPhaseAt
    $script:LastPhaseAt = $now
    Write-Host ("[{0:HH:mm:ss}] {1} ({2}s)" -f $now, $Message, [int]$span.TotalSeconds)
}

$py = '..\tools\venv\Scripts\python.exe'
# No venv yet: say how to make one, as build-and-install.sh does, instead of building first and then failing
# on "python.exe is not recognized" (#1142, #3187).
if (-not (Test-Path $py)) { throw 'run: py -3 -m venv tools\venv; tools\venv\Scripts\pip install -r tools\requirements.txt (from the repo root). Nothing was built or sent to the TV.' }
# Below minSdk, pm install refuses the APK with INSTALL_FAILED_OLDER_SDK, and only after Gradle has built it
# and b64push has pushed it (#576). Ask the TV first; the number comes from app\build.gradle (#3187).
$minSdk = Select-String -Path 'app\build.gradle' -Pattern '^\s*minSdk\s+(\d{1,3})\s*$' -ErrorAction SilentlyContinue |
    Select-Object -First 1 | ForEach-Object { [int]$_.Matches[0].Groups[1].Value }
$ErrorActionPreference = 'Continue'
Say 'Checking the TV'
$tvSdk = "$(@(& $py -I ..\tools\tv.py 'getprop ro.build.version.sdk' 2>$null) -join '')" -replace '[^0-9]', ''
$ErrorActionPreference = 'Stop'
if ($minSdk -and $tvSdk -and [int]$tvSdk -lt $minSdk) {
    throw "this TV runs SDK $tvSdk and the launcher is built with minSdk $minSdk (app\build.gradle), so pm install would answer INSTALL_FAILED_OLDER_SDK. Nothing was built, pushed or disabled. The debloat half of the repo still applies to that set; the launcher half would need your own build with a lower minSdk (docs/TROUBLESHOOTING.md)."
}

# The applicationId the APK is built under. Omitted, app\build.gradle's default is used, read from the file so
# this script keeps no second copy of it. Every step below (build, start, verify, grants) addresses this value.
$gradleDefault = Select-String -Path 'app\build.gradle' -Pattern "gradleProperty\('launcherApplicationId'\)\.getOrElse\('([^']*)'\)" -ErrorAction SilentlyContinue |
    Select-Object -First 1 | ForEach-Object { $_.Matches[0].Groups[1].Value }
if (-not $gradleDefault) { $gradleDefault = 'com.gathin.tvhome' }
$appId = if ($LauncherApplicationId) { $LauncherApplicationId } else { $gradleDefault }
# The activity and service classes stay in the Java namespace, which does not follow the applicationId. With
# the default identity the two are the same package and the shorthand "-n com.gathin.tvhome/.MainActivity" is
# what every existing doc shows; under an allowlisted id they differ and the shorthand names a class that does
# not exist, so the class is spelled out. One prefix gives both forms, as in build-and-install.sh.
$gradleNamespace = Select-String -Path 'app\build.gradle' -Pattern "^\s*namespace\s+['""]([^'""]*)['""]" -ErrorAction SilentlyContinue |
    Select-Object -First 1 | ForEach-Object { $_.Matches[0].Groups[1].Value }
if (-not $gradleNamespace) { $gradleNamespace = $gradleDefault }
$appClassPrefix = if ($appId -eq $gradleNamespace) { '.' } else { "$gradleNamespace." }
if ($LauncherApplicationId) { Write-Host "Building under applicationId $appId (-LauncherApplicationId; classes stay in $gradleNamespace)" }

# SKIP_BUILD=1 installs the APK already built (tools\docker-build.ps1 builds it in Docker, with no JDK here).
if ($env:SKIP_BUILD -ne '1') {
    if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\java.exe")) {
        $jbr = Get-ChildItem 'C:\Program Files\Android' -Directory -ErrorAction SilentlyContinue |
            ForEach-Object { Join-Path $_.FullName 'jbr' } | Where-Object { Test-Path "$_\bin\java.exe" } | Select-Object -First 1
        if (-not $jbr) { throw 'Set JAVA_HOME to a JDK 17+ (Android Studio ships one in its jbr folder)' }
        $env:JAVA_HOME = $jbr
    }
    $sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
    if (-not (Test-Path local.properties)) {
        # A Java properties file: \uXXXX keeps a non-ASCII user name that the ASCII encoding would write as "?".
        [regex]::Replace("sdk.dir=$($sdk -replace '\\', '\\')", '[^\x00-\x7F]', { '\u{0:x4}' -f [int][char]$args[0].Value }) |
            Out-File -Encoding ascii local.properties
    }

    # -BootListing: the do-nothing BootListing receiver built enabled (Hisense Launch Management, #3304).
    $env:ORG_GRADLE_PROJECT_bootListing = if ($BootListing) { 'true' } else { 'false' }
    # The Gradle wrapper downloads its distribution on the first build (~136 MB) and then the dependencies.
    # Say so before Gradle runs, or the silent wait looks like a hang (#4860).
    $gradleDist = Select-String -Path 'gradle\wrapper\gradle-wrapper.properties' -Pattern 'distributionUrl=.*/([^/]+)\.zip' -ErrorAction SilentlyContinue |
        Select-Object -First 1 | ForEach-Object { $_.Matches[0].Groups[1].Value }
    $gradleHome = if ($env:GRADLE_USER_HOME) { $env:GRADLE_USER_HOME } elseif ($env:USERPROFILE) { Join-Path $env:USERPROFILE '.gradle' } else { Join-Path $env:HOME '.gradle' }
    if ($gradleDist) {
        $distDir = Join-Path $gradleHome ('wrapper\dists\' + $gradleDist)
        $cached = (Test-Path -LiteralPath $distDir) -and [bool](Get-ChildItem -LiteralPath $distDir -ErrorAction SilentlyContinue)
        if (-not $cached) {
            $version = $gradleDist -replace '^gradle-', '' -replace '-bin$', ''
            Say "First build: downloading Gradle $version (~136 MB) and dependencies; this can take several minutes"
        }
    }
    Say 'Building the launcher APK'
    if ($LauncherApplicationId) {
        .\gradlew.bat assembleRelease --console=plain "-PlauncherApplicationId=$appId"
    } else {
        .\gradlew.bat assembleRelease --console=plain
    }
    if ($LASTEXITCODE -ne 0) { throw 'Gradle build failed' }
} elseif (-not (Test-Path 'app\build\outputs\apk\release\app-release.apk')) {
    throw 'SKIP_BUILD=1 but there is no app\build\outputs\apk\release\app-release.apk; build it first (tools\docker-build.ps1)'
}

# Which app owns Home differs by build; ask the TV, but only accept a launcher we recognise (the answer
# can also be Android's chooser "android", the setup wizard, or another third-party launcher).
# ColorOS TV's com.heytap.tv.launcher stays out of the list below: recognising it would disable
# the stock home, and the default applicationId is refused as Home on that firmware.
# docs/devices/oppo-k9-55-oppocnm632.md.
$knownStock = @('com.google.android.tvlauncher', 'com.google.android.apps.tv.launcherx', 'com.google.android.leanbacklauncher', 'com.mitv.tvhome', 'com.droidlogic.mboxlauncher')
# A -StockLauncher none passed in keeps the stock launcher as Home on purpose (stock_home_redirect), so the Home
# check after the install accepts it (#4070). The none picked below when Home is already ours does not.
$keepStockHome = $StockLauncher -eq 'none'
if (-not $StockLauncher) {
    Say 'Checking which launcher owns Home'
    $homePkg = & $py -I ..\tools\tv.py 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME' | Select-Object -Last 1
    if ($LASTEXITCODE -ne 0 -or -not $homePkg) { throw 'could not ask the TV which launcher owns Home; check -TvHost and the debugging prompt, or pass -StockLauncher <package>' }
    $homePkg = "$homePkg".Trim().Split('/')[0]
    if ($knownStock -contains $homePkg) { $StockLauncher = $homePkg }
    elseif ($homePkg -eq $appId) { $StockLauncher = 'none'; Write-Host 'Home already belongs to this launcher; nothing will be disabled.' }
    elseif ($homePkg -eq 'android') {
        # Android's chooser: launchers tie and no default is set (a restore followed by a re-applied list
        # ends here). Take the one known stock launcher among the HOME claimants, if there is exactly one.
        $claimants = (& $py -I ..\tools\tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME') -join "`n"
        if ($LASTEXITCODE -ne 0) { throw 'could not query Home claimants; stock launcher was left untouched' }
        $found = @($knownStock | Where-Object { $claimants -match ([regex]::Escape($_) + '/') })
        if ($found.Count -eq 1) { $StockLauncher = $found[0]; Write-Host "Home is Android's chooser; the stock launcher among the candidates is $StockLauncher." }
        else {
            # Name the TV's actual HOME claimants so the message lists the packages that could be passed
            # as -StockLauncher, matching build-and-install.sh (#3471).
            $candidates = (($claimants -split "`n") | ForEach-Object { if ($_ -match '([A-Za-z0-9_.]+)/') { $Matches[1] } } | Sort-Object -Unique) -join ' '
            throw "Home is Android's launcher chooser and $($found.Count) known stock launchers claim Home: pick a default on the TV first, or run again with -StockLauncher <package to disable> or -StockLauncher none.`nHOME candidates on this TV: $candidates"
        }
    }
    else {
        # List the TV's actual HOME claimants so the message names the packages that could be passed as
        # -StockLauncher, instead of leaving the reader to find them by hand (#3471).
        $candidatesRaw = (& $py -I ..\tools\tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME') -join "`n"
        $candidates = if ($LASTEXITCODE -eq 0) { (($candidatesRaw -split "`n") | ForEach-Object { if ($_ -match '([A-Za-z0-9_.]+)/') { $Matches[1] } } | Sort-Object -Unique) -join ' ' } else { '' }
        $msg = "Home currently resolves to '$homePkg', which is not a stock launcher this script knows (android = launcher chooser, com.google.android.tungsten.setupwraith = setup wizard, see README Troubleshooting; anything else = another launcher is the default)."
        if ($candidates) { $msg += "`nHOME candidates on this TV: $candidates" }
        throw "$msg`nRun again with -StockLauncher <package to disable> or -StockLauncher none."
    }
}
Write-Host "Stock launcher: $StockLauncher"
# Skyworth/Coocaa's persistent key service crashes on app buttons with launcherx disabled once a second user
# exists (see build-and-install.sh, #2973), so stop before anything is pushed.
if ($StockLauncher -eq 'com.google.android.apps.tv.launcherx') {
    # Both probes chain with && so the marker prints only if both queries succeeded: a failed call must stop, not pass.
    $probe = (& $py -I ..\tools\tv.py 'pm list packages --user 0 com.smartdevice.global.service && pm list users && echo launcherx-guard-probed') -join "`n"
    $probeOk = $LASTEXITCODE -eq 0
    $probeLines = @($probe -split '\r?\n')
    if (-not $probeOk -or $probeLines -cnotcontains 'launcherx-guard-probed') {
        $detail = (($probeLines | Where-Object { $_ } | Select-Object -Last 5) -join "`n")
        if ($detail) { $detail = "`n$detail`n" } else { $detail = ' ' }
        throw "could not check this TV for a second Android user and com.smartdevice.global.service.$detail" + "Nothing was pushed or disabled. Run again, or use -StockLauncher none to keep launcherx and skip the check."
    }
    $users = @($probeLines | Where-Object { $_ -match 'UserInfo\{' }).Count
    if ($probeLines -ccontains 'package:com.smartdevice.global.service' -and $users -gt 1) {
        throw "this TV has $users Android users and com.smartdevice.global.service, which crashes on the remote's app buttons once launcherx is disabled, until RescueParty resets settings (#2973). Nothing was pushed or disabled. Keep launcherx and run again with -StockLauncher none (stock_home_redirect), or remove a profile nobody uses with 'pm remove-user <id>' first; docs/TROUBLESHOOTING.md has both."
    }
}
$disableStock = if ($StockLauncher -eq 'none') { 'echo stock launcher left alone' } else { "pm disable-user --user 0 $StockLauncher" }

$apk = 'app\build\outputs\apk\release\app-release.apk'
Say 'Pushing the APK to the TV'
& $py -I ..\tools\b64push.py $apk /data/local/tmp/tvhome.apk
if ($LASTEXITCODE -ne 0) { throw 'APK upload failed' }
Say 'Installing the APK'
$out = & $py -I ..\tools\tv.py 'pm install -r /data/local/tmp/tvhome.apk; rm -f /data/local/tmp/tvhome.apk'
Write-Host $out
if ("$out" -match 'INSTALL_FAILED_OLDER_SDK') {
    # The preflight above missed it (getprop did not answer, or an APK built elsewhere): name the real cause.
    throw "pm install refused the APK as too new for this set (INSTALL_FAILED_OLDER_SDK): the TV runs an older SDK than the launcher's minSdk $(if ($minSdk) { $minSdk } else { 'in app\build.gradle' }). The stock launcher was left untouched; see docs/TROUBLESHOOTING.md."
}
if ($LASTEXITCODE -ne 0 -or "$out" -notmatch 'Success') { throw 'pm install failed; the stock launcher was left untouched' }
# Stop the instance Android restarted mid-update, which can come up non-occluding (see build-and-install.sh,
# #1101), and write back a key helper the force stop took off the list. Through stdin: Windows PowerShell 5.1
# drops the inner double quotes from a native argument.
('s=$(settings get secure enabled_accessibility_services); a=$(settings get secure accessibility_enabled); am force-stop ' + $appId + '; case "$s" in *' + $appId + '*) settings put secure enabled_accessibility_services ""; settings put secure enabled_accessibility_services "$s"; settings put secure accessibility_enabled "$a" ;; esac') |
    & $py -I ..\tools\tv.py --batch | Out-Null
# Start the launcher on its own, before Home or the stock launcher is touched (see build-and-install.sh, #239):
# Home moves to it only in the batch below, after this start check passed, so a launcher that does not
# start is never left as Home (#3187). Android 9 only accepts a component for set-home-activity.
# in the batch a failed start only prints an Error line and the stock launcher would be disabled anyway.
# With -StockLauncher none the stock launcher stays Home (stock_home_redirect): a MAIN+HOME start would make this
# launcher the home process until a restart, and Android then blocks the stock launcher's button launches (#1274).
$startCmd = if ($StockLauncher -eq 'none') { "am start -W -n $appId/${appClassPrefix}MainActivity" }
            else { "am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n $appId/${appClassPrefix}MainActivity" }
Say 'Starting the launcher'
$start = (& $py -I ..\tools\tv.py $startCmd) -join "`n"
Write-Host $start
if ($LASTEXITCODE -ne 0 -or $start -notmatch 'Status: ok' -or $start -match '(?m)^Error') { throw "the new launcher did not start (see above); $StockLauncher was left enabled" }
if ($StockLauncher -eq 'none') { Say 'Compiling the launcher' } else { Say 'Disabling the stock launcher' }
@(
    "pm grant $appId android.permission.ACCESS_FINE_LOCATION 2>/dev/null; echo location-granted",
    "cmd package compile -m speed -f $appId",
    $disableStock
) | & $py -I ..\tools\tv.py --batch
# A failed batch is not fatal here: the stock launcher may already be disabled, so fall through to the
# Home check, which rolls back when Home is not ours.
if ($LASTEXITCODE -ne 0) { Write-Warning "tv.py --batch failed (exit code $LASTEXITCODE); checking where Home ended up" }

# set-home-activity on its own, so its result is read (build-and-install.sh does the same): our
# launcher is a HOME candidate whenever it is installed, so the chooser check below cannot tell a
# switch that took from one that did not on its own (#4068). It prints "Success" when the preference
# took; anything else means it did not.
Say 'Setting Home'
$setHomeOut = (& $py -I ..\tools\tv.py "cmd package set-home-activity --user 0 $appId/${appClassPrefix}MainActivity" 2>$null) -join "`n"
$setHomeOk = ($LASTEXITCODE -eq 0 -and $setHomeOut -match 'Success')

$homeQuery = 'cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME'
# Home's owner, or '' when the TV cannot be reached: $null.Trim() would throw past the rollback.
function Get-HomeNow {
    $ErrorActionPreference = 'Continue'
    $line = @(& $py -I ..\tools\tv.py $homeQuery 2>$null) | Where-Object { $_ -match '\S' } | Select-Object -Last 1
    if ($LASTEXITCODE -ne 0) { return '' }
    "$line".Trim()
}
# Put the stock launcher back and check that it took. A TV whose new Home does not start can only be
# rescued over ADB, so the commands also go into a local file (build-and-install.sh does the same).
function Undo-Handover {
    if ($StockLauncher -eq 'none') {
        Write-Warning 'Home is not the new launcher, and no stock launcher was disabled; nothing to roll back.'
        return $false
    }
    $ErrorActionPreference = 'Continue'
    & $py -I ..\tools\tv.py "pm enable --user 0 $StockLauncher" 2>$null | Out-Null
    $enableExit = $LASTEXITCODE
    if ($enableExit -ne 0) { Write-Warning "stock launcher enable failed (exit code $enableExit); checking recovery" }
    # set-home-activity needs pkg/activity on Android 9, so resolve the stock component on the TV.
    & $py -I ..\tools\tv.py "cmd package set-home-activity --user 0 `$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME $StockLauncher | tail -n 1)" 2>$null | Out-Null
    $setHomeExit = $LASTEXITCODE
    if ($setHomeExit -ne 0) { Write-Warning "stock Home restore failed (exit code $setHomeExit); checking recovery" }
    $back = Get-HomeNow
    if ($enableExit -eq 0 -and $setHomeExit -eq 0 -and $back -like "$StockLauncher/*") { Write-Warning "$StockLauncher owns Home again."; return $true }
    $homeDir = if ($env:USERPROFILE) { $env:USERPROFILE } elseif ($env:HOME) { $env:HOME } else { (Get-Location).Path }
    $rec = Join-Path $homeDir ("cleanyourtv-handover-" + ($TvHost -replace '[^A-Za-z0-9._-]', '_') + '.txt')
    $lines = @(
        "# cleanyourtv: the launcher handover on $TvHost did not finish. From the repo root:",
        "tools\venv\Scripts\python.exe tools\tv.py 'pm enable --user 0 $StockLauncher'   # with `$env:TV_HOST='$TvHost'",
        "tools\venv\Scripts\python.exe tools\tv.py 'cmd package set-home-activity --user 0 `$(cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME $StockLauncher | tail -n 1)'",
        "# then check: tools\venv\Scripts\python.exe tools\tv.py '$homeQuery'"
    )
    try { $lines | Out-File -Encoding ascii $rec } catch { $rec = '' }
    Write-Warning "recovery is incomplete; Home still resolves to '$(if ($back) { $back } else { 'nothing' })'."
    if ($rec) { Write-Warning "The commands that finish it are in $rec; the TV still needs ADB for them." }
    else { Write-Warning "Re-run once the TV answers: pm enable --user 0 $StockLauncher, then set its Home activity." }
    return $false
}
# Order matters, see build-and-install.sh: start the new launcher, disable the stock one, set the
# preference last, then check where Home ended up and put the stock launcher back if it is not ours.
Say 'Checking Home'
$homeNow = Get-HomeNow
# A second launcher (e.g. Projectivy) can keep claiming Home, so resolve-activity answers with the
# chooser ("android") even though set-home-activity took. Keep the handover only when set-home-activity
# reported Success and our launcher is among the claimants; otherwise fall through to the rollback (#4068).
if ($homeNow -eq 'android' -and $setHomeOk) {
    $claimants = (& $py -I ..\tools\tv.py 'cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME') -join "`n"
    if ($claimants -match ([regex]::Escape($appId) + '/')) {
        $homeNow = "$appId/chooser"
        Write-Host "Home is Android's chooser; set-home-activity reported Success and $appId is a registered HOME candidate (a second launcher also claims Home), so the handover is kept."
    }
}
if ($homeNow -and $homeNow -notlike "$appId/*" -and $keepStockHome) {
    Write-Host "Home stays $homeNow, as -StockLauncher none disabled nothing (stock_home_redirect)."
    if (-not $HomeKeyService) { Write-Warning 'Without -HomeKeyService nothing sends Home here; run again with it for stock_home_redirect.' }
}
elseif ($homeNow -notlike "$appId/*") {
    $reason = if ($homeNow) { "Home resolves to '$homeNow', not to the new launcher" } else { 'the TV stopped answering while Home was being switched, so the outcome is unknown' }
    $restored = Undo-Handover
    $hint = if ($homeNow) { ' On Google TV this usually means com.google.android.tungsten.setupwraith also claims Home: add it to your debloat list (see README, Troubleshooting), apply it, then run this script again.' } else { '' }
    throw "$reason; $(if ($restored) { "$StockLauncher was re-enabled." } else { 'recovery is incomplete (see above).' })$hint"
}
else { Write-Host "Home now resolves to $homeNow" }
# Optional accessibility services, appended to enabled_accessibility_services without dropping others.
function Enable-Service([string]$Name) {
    $svc = "$appId/${appClassPrefix}${Name}"
    $full = "$appId/${gradleNamespace}.${Name}"
    # Through stdin: Windows PowerShell 5.1 drops the inner double quotes from a native argument, and the
    # TV's shell then fails with "no closing quote" while the service stays off.
    # TCL names the op AUTO_START or APP_AUTO_START; without write-settings the grant is lost at the next reboot.
    ('cmd appops set ' + $appId + ' AUTO_START allow 2>/dev/null; cmd appops set ' + $appId + ' APP_AUTO_START allow 2>/dev/null; appops write-settings 2>/dev/null; s=$(settings get secure enabled_accessibility_services); case ":$s:" in *:' + $svc + ':*|*:' + $full + ':*) settings put secure enabled_accessibility_services ""; settings put secure accessibility_enabled 0; sleep 1; settings put secure enabled_accessibility_services "$s" ;; :null:|::) settings put secure enabled_accessibility_services ' + $svc + ' ;; *) settings put secure enabled_accessibility_services "$s:' + $svc + '" ;; esac; settings put secure accessibility_enabled 1; echo ' + $Name + ' enabled') |
        & $py -I ..\tools\tv.py --batch
    if ($LASTEXITCODE -ne 0) { throw "could not enable $Name (tv.py exit code $LASTEXITCODE); Home is already the new launcher" }
}
if ($InputKeyService -or $HomeKeyService) { Say 'Enabling the key services' }
if ($InputKeyService) { Enable-Service 'InputKeyService' }
if ($HomeKeyService) { Enable-Service 'HomeKeyService' }
# The grant follows the switch on every install: pm install -r keeps a grant, so a run without the switch takes it
# back. WRITE_SECURE_SETTINGS opens every secure and global setting, not only the accessibility list.
# tv.py does not hand back the TV shell's exit status, so each side prints its marker only once the TV shows the
# state it wants, and the install stops when the marker is missing (see build-and-install.sh). The steps are the
# same text as there, which tests/test_launcher_secure_ack.py checks.
$secure = 'android.permission.WRITE_SECURE_SETTINGS'
$read = 's=$(dumpsys package ' + $appId + ') && case "$s" in *"DUMP TIMEOUT"*) ;; *"' + $secure + ': granted=true"*)'
if ($RestoreKeyServices) {
    $step = 'pm grant ' + $appId + ' ' + $secure + ' && ' + $read + ' echo restore-granted ;; esac'; $mark = 'restore-granted'
    $hint = 'the launcher does not hold it, so restore_key_services cannot put the helpers back'
} else {
    $step = 'pm revoke ' + $appId + ' ' + $secure + '; ' + $read + ' ;; *"' + $secure + '"*) echo secure-settings-revoked ;; esac'
    $mark = 'secure-settings-revoked'
    $hint = 'the launcher may still hold it; run again with -RestoreKeyServices to keep it on purpose'
}
Say 'Finishing the install'
$out = ($step | & $py -I ..\tools\tv.py --batch) -join "`n"
Write-Host $out
# Only a line that is the marker and nothing else counts: tv.py --batch echoes the step, which contains it too.
if (($out -split '\r?\n') -cnotcontains $mark) { throw "WRITE_SECURE_SETTINGS is not in the state this install asked for ($mark missing): $hint. The launcher is installed and is Home. Check by hand: tools\tv.py 'dumpsys package $appId'" }
$totalSeconds = [int](((Get-Date) - $script:StartedAt).TotalSeconds)
Write-Host ("[{0:HH:mm:ss}] Done in {1}s" -f (Get-Date), $totalSeconds)
Write-Host 'Installed. Press Home on the remote to see it.'
