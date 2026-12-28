# Acerpure 32-inch 720p Google TV (DAC41F)

This note records one owner's [report on issue #4438](https://github.com/Gathin23/cleanyourtv/issues/4438). It is a single failure, not a tested debloat list: the report carries no package list, and the session broke before one was written down.

| Field | Reported value |
|---|---|
| Retail model | Acerpure 32-inch 720p Google TV (DAC41F) |
| Board | `anglelake` (`ro.product.device`) |
| Android / SDK | Google TV on Android 11 / API 30 |
| Firmware | `RTK2.230523.103` (`ro.build.display.id`) |
| Debloat list | none: no list has been validated on this unit |

## The stock launcher has to stay enabled

Disabling `com.google.android.apps.tv.launcherx` on this unit "triggers a black screen / system hang until re-enabled", in the owner's words, and the way back was ADB rather than the remote:

```sh
TV_HOST=<tv ip> tools/tv.py 'pm enable --user 0 com.google.android.apps.tv.launcherx'
```

then a power cycle. Their conclusion, kept here rather than widened: keep the stock launcher enabled on this set and open `com.gathin.tvhome` from it, instead of handing Home over and disabling launcherx.

That is the shape of the "Black screen at every boot after the launcher change" entry in [TROUBLESHOOTING](../TROUBLESHOOTING.md), and the two commands it prints are what settle it before anything is disabled: one asks whether an activity answers HOME while the user is still locked, the other whether this launcher declares that it can start in that state. Where nothing answers, the stock launcher stays and the new one is reached from it; `stock_home_redirect` in [themes/README.md](../../themes/README.md) is the switch that keeps the stock Home enabled while Home presses land on this launcher.

## What the two checks print

On 2026-12-02 the owner ran those two commands on this unit, with `launcherx` still enabled and `com.gathin.tvhome` installed, and posted the output on the issue. Five activities answer HOME, each with `isDefault=true`:

```text
priority=2     com.google.android.apps.tv.launcherx/.home.HomeActivity
priority=1     com.google.android.tungsten.setupwraith/.RecoveryActivity
priority=0     com.gathin.tvhome/.MainActivity
priority=-999  com.realtek.keyintercept/.fallbackhome.FallbackHome
priority=-1000 com.android.tv.settings/.system.FallbackHome
```

Two things follow from that list. The stock launcher's HOME filter declares a higher priority than this launcher's, which is the case the TROUBLESHOOTING entry says can make `set-home-activity` print `Success` and change nothing, so unless a preferred Home has been set and sticks, the resolver may favour `launcherx` on this set. And the board does have `FallbackHome` activities, two of them, so the "no `FallbackHome`" case that entry describes does not apply here.

The second command prints `PARTIALLY_DIRECT_BOOT_AWARE` for both `launcherx` and `com.gathin.tvhome`. For this launcher that is the answer the TROUBLESHOOTING entry already predicts - `HomeKeyService` declares the flag and `MainActivity`, the activity that answers HOME, does not - so it settles nothing about direct boot on its own; the `FallbackHome` rows above show the board has fallbacks, not what actually starts before the first unlock.

## What the report does not settle

No package list, and no word on whether `com.gathin.tvhome` had been set Home by hand before `launcherx` was disabled: the query above was taken afterwards, with `launcherx` enabled again, so it shows the ranking the resolver gets on a fresh install, not the state at the moment of the black screen. Nor does the report say whether the screen came back without the power cycle. So this note does not claim another DAC41F behaves the same way, and it names no package to disable on this board: it records one unit where the Home handover has to be checked first, and a way back that needs ADB already open.

## Debloat status

No debloat list has been validated for this TV. The stock launcher remains enabled.
