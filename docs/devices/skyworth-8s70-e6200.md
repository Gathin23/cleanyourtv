# Skyworth 55E6200 / 8S70_E6200 (China domestic, Android 5.0.1)

A mainland-China Coocaa/Skyworth set (`com.tianci.*` / `com.coocaa.*`) on Android 5.0.1, reported in
[#4758](https://github.com/Gathin23/cleanyourtv/issues/4758). It is a note rather than an example list
for the reason the other Android 5 notes in this folder are: `pm disable-user` is refused for the shell,
so `tools/disable.sh` applies nothing here, and the package set below is one an owner sends with
`pm hide` by hand.

Every command and every reading on this page is the reporter's own, run on his unit. Nothing was re-run
for this page.

> **Warning:** `com.tianci.ipc` must stay. Hidden, several Settings pages lose their entries and the
> Wi-Fi page comes up blank; `pm unhide com.tianci.ipc` brings it back at once.

## Device

| Field | Value |
| :--- | :--- |
| Retail model | Skyworth 55E6200 (创维 55E6200, China domestic) |
| Product / device | `8S70_E6200` / `full_sky828_8s70` |
| ABI | `arm64-v8a` |
| Android / SDK | 5.0.1 / 21 |
| Firmware | `017.007.190` |
| RAM | 1.45 GB |
| System config | `/system/pcfg/8S70_E6200/config/` (`bootQueue.xml`, `general_config.xml`) |

Two notes beside this one are the same firmware family and worth reading first:
[skyworth-9r52-g6.md](skyworth-9r52-g6.md) (55G6, Android 5.1.1) for `coocaa_guard`, the
`persist.service.homepage.*` props and the accessibility relay, and
[skyworth-8r40-k5c.md](skyworth-8r40-k5c.md) (8R40_K5C, Android 8.0) for the About-page dependency in
Trap 3.

## Trap 1: `pm disable-user` is refused, `pm hide` is the lever

```
$ adb shell pm disable-user --user 0 com.tianci.ad
Error: java.lang.SecurityException: Permission Denial: attempt to change component
state from pid=8138, uid=2000, package uid=1000
```

`pm disable` fails the same way: the shell is uid 2000 and a system package is uid 1000, and this 5.0.1
build does not let the shell change a system package's state.

`pm hide <pkg>` answers `new hidden state: true` and the process really stops - `ps` found
`com.tianci.logcatcher` gone and still gone 20 s later - and `pm unhide` rolls it back. Whether a hidden
package stays hidden across a reboot was not checked on this set; the one case where it does not is
`com.tianci.ad`, which the firmware starts again by name (Trap 4).

`tools/disable.sh` sends only `pm disable-user`, and `tools/restore.sh` only `pm enable`, which cannot
undo a hide, so neither applies to this chassis.
[examples/ffalcon-r34a0-cn](../../examples/ffalcon-r34a0-cn/debloat.txt) is the list in the tree built the
same way, and its header carries the `pm hide` batch.

## Trap 2: `com.tianci.ipc` feeds the Settings app

Hiding it empties several entries in Settings and leaves the Wi-Fi page blank, because the Settings app
reads its data through this package; `pm unhide` restores the page immediately.
[`examples/skyworth-8r40-k5c/debloat.txt`](../../examples/skyworth-8r40-k5c/debloat.txt) disables `com.tianci.ipc` on that board as an "IPC helper" -
do not copy that line to a 55E6200.

## Trap 3: the About page's ADB switch needs three packages

`com.tianci.de`, `com.skyworthdigital.stb.dataprovider` and `com.coocaa.sky.ccapi` are all present here,
and the reporter confirms the dependency [8R40_K5C](skyworth-8r40-k5c.md) records for them: hide the
three together and the About page - where this family keeps its ADB toggle - comes up blank, which
leaves no way to switch ADB back on. This page does not name where the 55E6200 keeps its toggle, so find
it and open it after every batch before hiding anything in that group.

## Trap 4: `coocaa_guard` starts a hidden boot-queue package again

`/system/pcfg/8S70_E6200/config/bootQueue.xml` starts, in this order:

```
com.tianci.tv           1 s
com.tianci.system       1.2 s
com.tianci.user         0.8 s
com.tianci.de           1 s
com.tianci.ad           1 s
com.tianci.push         1.2 s
com.tianci.appstore     0.1 s
com.tianci.stbservice   2 s
com.tianci.smartscreen  2 s
```

`com.tianci.ad` is the boot ad. Hidden and then force-stopped, it was back within 5 s:
`/system/vendor/bin/coocaa_guard` starts it by component name, which a hidden state does not block. So on
this chassis the boot ad cannot be removed from the shell, and hiding a package in that queue is not a
reliable way to keep it off. Whether the guard also restarts the other entries in the queue was not
tested.

## Debloat (hidden, process confirmed gone)

```
com.tianci.logcatcher      # log upload (/system/vendor/app/SkyDataService)
com.tianci.autoinstaller   # installs promo APKs at boot (/system/vendor/app/SkyAutoInstaller)
com.tianci.push            # push notifications (/system/vendor/app/SkyPushService)
com.coocaa.mall            # shopping portal
com.tianci.eduplatform     # education promos
com.tianci.weather         # weather
com.skyworth.tv_browser    # browser
com.coocaa.x.app.hall      # app hall (/system/vendor/app/SkyHall)
# com.tianci.ad            # left out on purpose: coocaa_guard restarts it within 5 s (Trap 4)
```

One `pm hide` per shell call, a few at a time, is how he applied it; his check after each batch was
`adb shell ps` for the package's process. Kept on purpose: `com.tianci.ipc` (Trap 2), the three
About-page packages (Trap 3), and the rest of `bootQueue.xml` - `com.tianci.tv`, `com.tianci.system`,
`com.tianci.user`, `com.tianci.de`, `com.tianci.appstore`, `com.tianci.stbservice` and
`com.tianci.smartscreen`.

## Home

`com.gathin.tvhome` declares `minSdk` 26 and `adb install` on this set answers
`INSTALL_FAILED_OLDER_SDK` (API 21), so a 55E6200 is debloat only.

The reporter changed Home by pointing `persist.service.homepage.pkg` and `.cls` at a third-party launcher
and says it worked on his unit. Two cautions from the siblings: on [9R52_G6](skyworth-9r52-g6.md) those
props are rewritten from the read-only pcfg at every boot, and on [8R40_K5C](skyworth-8r40-k5c.md)
setting `persist.service.homepage.switch 0` kept adbd from starting after a reboot. Neither was checked
across a reboot on a 55E6200.

## Measured

He reports `MemFree` 100 MB → 199 MB after the hides. The same sentence covers three promo packages that
`com.tianci.autoinstaller` had pulled into `/data/app` at boot (their timestamps are the system's zero
time) and that he removed by hand, so the figure is not the hides' alone - and this repository disables
and never uninstalls, which is why only the hides are listed above. His summary counts seven hidden
packages where the block above names eight; the report does not say which one he put back.

## Untested

- Whether any of the eight hides survives a reboot; only `com.tianci.ad`'s return was observed, and that
  was the guard starting it.
- Where this chassis keeps its ADB toggle, and whether the About page survives a batch of hides.
- The `persist.service.homepage.*` Home change across a reboot.
