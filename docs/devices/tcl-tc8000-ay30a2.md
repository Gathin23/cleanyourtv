# TCL tc8000_ay30a2 (China, Android 11): debloat, then hand Home back

Checked on a real set on 2026-10-24. The debloat list and the Inputs config live in
[`examples/tcl-tc8000-ay30a2/`](../../examples/tcl-tc8000-ay30a2/debloat.txt).

Checked again on 2026-10-31 on build `RQ3A.210705.001.2026042801`: the debloat half still works,
but the launcher half no longer does — the newer verifier refuses every HOME package
([Newer firmware blocks the launcher](#newer-firmware-2026042801-blocks-the-launcher)).

## Identify the firmware

| Field | Observed value |
|---|---|
| `ro.product.model` / `name` / `device` | `tc8000_ay30a2` |
| `ro.product.board` / `ro.board.platform` | `ohm` / `TC8000` |
| `ro.hardware` | `amlogic` |
| Android / SDK | `11` / `30` |
| `ro.build.display.id` | `RQ3A.210705.001.2024101221 release-keys` (2026-10-24); `RQ3A.210705.001.2026042801 release-keys` (2026-10-31) |
| Security patch | `2022-09-05` |
| ABI | `armeabi-v7a`, `armeabi` (no arm64) |
| RAM | 3.8 GB (3,933,552 K) |
| Stock home | `com.tcl.cyberui` 7.6.08 (灵控桌面), the only HOME activity until another is installed |

This is an older China image than [`tcl-mt9655-cn-android14`](tcl-mt9655-cn-android14.md).
On build `2024101221`, `adb install` of an APK that declares HOME succeeded: the same
`InstallConfig` row was present (`launcherStrategy` enabled, packages empty), but that build's
verifier did not enforce it. Build `2026042801` does — see below. Network ADB on port 5555
survived a reboot on both builds while the set's ADB switch stayed on.

## Newer firmware (2026042801) blocks the launcher

On the 2026-10-31 set, `pm install -r` of the launcher built from source (SDK 30 ≥ `minSdk` 26,
585,805-byte APK) failed before anything was changed on the TV:

```
Failure [INSTALL_FAILED_VERIFICATION_FAILURE]
```

The system log names the gate — it is the stock launcher's signature, not a parse error:

```
D OverseasAppConfig: pkgName = com.gathin.tvhome
I ActivityManager: Start proc ... com.android.packageinstaller/.verifier.VerifierReciver
W verifier: fetch signature info from: com.tcl.cyberui
W verifier: signature does not match for tcl com.gathin.tvhome, will not be installed!
```

`content query --uri content://com.tcl.providers.config/all` shows the same row as the older build
(`launcherStrategy` enabled, `packages` empty), so on this build a HOME package is accepted only if
it is signed with `com.tcl.cyberui`'s key. The TCL app store (and 电视卫士's USB installer, if it is
left enabled) may still install ordinary apps; neither was tried for a HOME package here, and the
MT9655 notes show the USB installer ending in the same signature refusal there
([`tcl-mt9655-cn-android14`](tcl-mt9655-cn-android14.md#the-launcher-cannot-be-replaced)).

A factory reset on the same set (2026-10-31) left the `InstallConfig` row and the refusal exactly
as they were, so resetting the TV does not unlock the launcher either; the row lives on the system
partition. After the reset the preloads changed slightly (`com.quark.yun.tv`, `com.tcl.qiyiguo`,
`com.newtv.cboxtv` and `com.gitv.dvb.live` were gone; `com.tcl.ffeducation`, `com.tcl.gamecenter`
and `com.tcl.tshop` appeared), and the list still applied cleanly.

So on `2026042801` the honest summary is **debloat only**: do not spend the session retrying
`adb install`, and do not disable `com.tcl.cyberui`. Only a TCL-signed build could replace Home
here, so CleanYourTV cannot on this build.

What was checked after the debloat on that build: 26 packages disabled with `pm disable-user`
(27 after the factory reset, with the three preloads above), the same list still disabled after one
full reboot (`pm list packages -d`), no entries in the crash
buffer, Wi-Fi and DNS working, and `com.tcl.tv`, `com.tcl.settings`, `com.tcl.systemserver`,
`com.sohu.inputmethod.sogou.tv`, `com.tcl.autopair`, `com.droidlogic.tvinput` (12 TV input
services bound) and `com.tcl.cyberui` all left enabled.

## Do not disable the stock launcher

`pm disable-user com.tcl.cyberui` leaves the boot with no activity that can be HOME.
`systemReady` starts cyberui specifically, and with it gone the boot animation does not finish
and the Home key does nothing. Re-enable the package over adb; it does not need a second reboot
to come back. Leave it installed and let the steps below pull the screen off it.

## Cold boot still opens cyberui first

`TclBootAppManager` logs `start home ... reason is systemReady` with `com.tcl.cyberui` even
after `cmd package set-home-activity` points at this launcher. `HomeKeyService` with
`stock_home_redirect` then opens this launcher. On the set checked here that hand-off was about
9 seconds after `systemReady`, and the focused window was this launcher's `MainActivity`.

Two TCL app ops have to allow the process to start. Without them `TclAppBootManagerImpl` logs
`forbid bind service` / skips `BOOT_COMPLETED` with `callee_does't_have_OP_AUTO_START_permission`,
and the set stays on cyberui:

```
adb shell appops set com.gathin.tvhome APP_AUTO_START allow
adb shell appops set com.gathin.tvhome APP_ASSOC_START allow
```

`config.json` sets `stock_home_redirect` to `com.tcl.cyberui`. Enable `HomeKeyService`
(`HOME_KEY_SERVICE=1` in `launcher/build-and-install.sh`, or the `settings` lines below) and keep
whatever else is already in the list (小T, `com.tcl.walleve`, if you did not disable it):

```
adb shell settings put secure enabled_accessibility_services \
 '<existing>:com.gathin.tvhome/com.gathin.tvhome.HomeKeyService'
adb shell settings put secure accessibility_enabled 1
```

## The remote may not wake the set while the helper stays bound

On this board a key-filtering accessibility service that is still bound with the screen off has
been reported to swallow the power key, so the set only comes back after the power cable is
pulled. `HomeKeyService` filters keys. This session checked a cold boot only, not a standby wake.

## Inputs

`com.droidlogic.tvinput` registers HDMI, AV and a tuner, but the useful picker is TCL's own
source panel. `config.json` points the Inputs pill at it. Checked: the pill opens the 信号源
panel (HDMI with connection state, TV, AV, cast). Keep `com.tcl.settings`. The remote's source
key is still handled by the firmware and does not need the pill.

## What debloat does not remove

The art screensaver (`com.tcl.appreciate.art`) is the stock dream and carries a membership
pitch. Point `screensaver_components` at `com.android.dreams.basic/.Colors`, or at this
launcher's clock dream, after the art package is disabled.

## Cached boot and STR-wake ad videos (removing the local files)

Even with `com.tcl.bootadservice` disabled, on some builds and already-used sets native code still
plays cached ad videos straight from `/data/system/ad` before any app runs:

- Cold boot: `bootanim` (`/system/bin/bootanimation`) reads `/data/system/ad/bootvideo/bootvideo.ts`.
- Normal standby (STR) wake: `strbootvideo` (`/system/bin/bootanimation -s screenOn`) reads
  `/data/system/ad/strbootvideo/bootvideo.ts` (a separate `oneshot` service declared in
  `/system/etc/init/bootanim.rc`).

`TclPowerManagerService` (in `/system/framework/tcl-service.jar`) checks before waking `strbootvideo`:
last sleep reason `99` (screenless / smart-speaker mode, `standbymode=2`) returns early with logcat
`Not start strbootvideo, cause SCREENLESS_MODE`; otherwise a missing
`/data/system/ad/strbootvideo/bootvideo.ts` returns with
`Not start strbootvideo, cause strFile not exist.`; only when the file exists does it start
`strbootvideo` (`ctl.start`). So `pm disable-user` on `com.tcl.bootadservice` is still needed to stop
new downloads, **but clearing the cached files on disk removes the rest of the ad**.

The shell user cannot `rm` under `/data/system/ad` (SELinux `ad_data_file`) and `setprop ctl.stop` is
denied. However, `com.tcl.bootadservice` (tested version `5.8.001`) has its **own built-in offline
deletion path** which deletes those folders with its platform `system` (uid 1000) identity. No root,
no `pm uninstall`, no system-partition edit, and reversible (`pm enable com.tcl.bootadservicee` while
online lets it fetch ads again). Tested on build `RQ3A.210705.001.2024112300` (2026-12-27):

How the official path works (verified from the APK bytecode):
- Its `MessageBoxReceiver` (action `com.tcl.bootadservice.msgReceiver`) reads `adMsgType` from the
  JSON string extra `msgData`: `1` = cold-boot ad (`startUpType` `"冷开机"``), `2` = STR ad
  (`"STR开机"``). Both the integer extra and non-empty JSON `msgData` must be passed, otherwise the
  JSON parse falls through to a non-delete branch.
- `AdService` calls `Utils.isNetworkAvailable()` (Android `NetworkInfo.isConnected()`), so deletion
  only runs **offline with Wi-Fi off and no default route** — changing Private DNS alone is not enough
  (Wi-Fi stays "connected" and it downloads instead). Each round waits `ad.json`'s `total_duration`
  (fallback 30 s) before its Handler `what=111` runs `Utils.deleteStrBootVideo` / `deleteBootVideo`
  in the `:bootad_tclpersis` process. Allow ~45 s per round.
- `isLoadStart` inside `AdService` skips overlapping runs: run `am force-stop` before each trigger.
- After `deleteAdDelayed`, the package must be re-disabled (`pm disable-user`) **before** Wi-Fi is
  turned back on, or reconnecting to the network can trigger a fresh download.

Because disabling Wi-Fi drops network ADB on port 5555, push the script below to the TV and run it
locally in the background with `nohup` (about 2 minutes end to end, Wi-Fi comes back by itself):

```sh
#!/system/bin/sh
# Save as bootad_clean.sh on a computer, then push and run on the TV:
#   adb -s <tv ip>:5555 push bootad_clean.sh /data/local/tmp/bootad_clean.sh
#   adb -s <tv ip>:5555 shell "chmod 755 /data/local/tmp/bootad_clean.sh; nohup sh /data/local/tmp/bootad_clean.sh >/dev/null 2>&1 &"
# Local log on TV: /data/local/tmp/bootad_clean.log
OUT=/data/local/tmp/bootad_clean.log
exec >> "$OUT" 2>&1
WIFI_ORIG=$(settings get global wifi_on)
cleanup() {
  pm disable-user --user 0 com.tcl.bootadservice
  am force-stop com.tcl.bootadservice
  svc wifi enable
  settings put global wifi_on "${WIFI_ORIG:-1}"
}
trap cleanup EXIT

svc wifi disable
settings put global wifi_on 0
sleep 4
for i in 1 2 3 4 5; do
  ip route | grep -q default || break
  svc wifi disable
  sleep 3
done
if ip route | grep -q default; then
  echo "ABORT: still online" ; exit 1
fi

for N in 2 1; do
  pm enable com.tcl.bootadservice
  sleep 1
  am force-stop com.tcl.bootadservice
  sleep 2
  am broadcast -a com.tcl.bootadservice.msgReceiver \
    -n com.tcl.bootadservice/.MessageBoxReceiver \
    --ei adMsgType "$N" --es msgData "{\"adMsgType\":$N}"
  sleep 45
done
```

After Wi-Fi returns (check `adb shell pm list packages -d` still lists
`package:com.tcl.bootadservice`):
- **Verify STR wake in normal standby (`standbymode=0`), not smart-speaker mode**: waking from
  screenless mode (`standbymode=2`) skips the video before checking files (`cause SCREENLESS_MODE`)
  and proves nothing about deletion. After normal STR sleep and wake, logcat shows
  `TclPowerManagerService: Not start strbootvideo, cause strFile not exist.` and `STR_RESUME_COMPLETED`
  right away, with no `Start strbootvideo` and no ad on screen. (On a set with a power-mode guard
  script that rewrites `standbymode` to `2` while the screen is on, pause that guard while testing.)
- **Cold boot (`adMsgType=1`)**: ran through the same official deletion path on
  `RQ3A.210705.001.2024112300`; a full power-unplug cold-boot check has not been run on this set yet
  (its kernel uptime had not been reset during the session).
- Once finished and verified, keep network ADB turned off unless you still need it.
