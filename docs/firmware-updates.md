# After a firmware update

[Back to the README](../README.md#after-a-firmware-update)

An update installs over the cleaned-up system: the listed packages come back, Home goes to the
stock launcher, and new preloads appear that no list mentions. Nothing else here notices, so
compare the TV with the list you applied.

## Open ADB again, then check

The check and `--fix` reach the TV over network ADB. If you closed ADB as
[Isn't ADB access a security hole?](faq.md#isnt-adb-access-a-security-hole) describes, open it again first: USB
debugging, and Network/ADB debugging if the TV has it, back on as in [Quick start](../README.md#quick-start)
step 1. On a TV whose port 5555 only opens through Wireless debugging, switch that on as well and pair
it again with the stock `adb`. From there either route works: `adb tcpip 5555`, as in
[Doing it by hand](../README.md#doing-it-by-hand), which usually lasts only until the TV reboots, or
keeping 5555 closed and checking over the paired transport, which the paragraph after the command below
describes.
Closing revoked this computer's authorisation, so the 5555 route asks "Allow USB debugging?" on the TV
when the check connects, where the paired route asks for nothing: its code was entered when you paired.
While ADB is closed the check can only report "could not reach the TV", even with the TV on and `TV_HOST`
right. Close ADB the same way once you are done. With it open:

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/<your tv>/debloat.txt
```

On Windows the same command is `tools\venv\Scripts\python.exe -I tools\check.py <list>`.

A TV that only offers Wireless debugging does not need the plaintext port at all: leave `adb tcpip 5555`
out, point `TV_ADB_BINARY` at the same platform-tools `adb` and `TV_HOST` at the Wireless debugging
connection port, and the check goes through the already paired transport, with nothing listening on 5555
and no "Allow USB debugging?" prompt to accept
([tools/native-adb.md](../tools/native-adb.md)). Read that port again before each run, since it changes
when Wireless debugging is toggled.

## Exit codes, and a weekly job

It exits with `0` when the TV still matches the list, `1` when something drifted, and `2` when it
could not check at all: the TV did not answer, nobody accepted the "Allow USB debugging?" prompt in
time, the list path is not there, the list disables Android's core packages, or, under `--fix`, the
recovery record for this TV and list cannot be read or updated (nothing is changed on the TV then).
A set that cannot say which app owns Home exits 2 as well: `cmd package` does not exist before
Android 7, and when `dumpsys activity` names no Home process either, the run has no report to make
and changes nothing ([#795](https://github.com/Gathin23/cleanyourtv/issues/795)). Those sets are read
from `dumpsys activity`, the same line `tools/disable.sh` already reads, so one that names its Home
process there is checked as usual.
Only 1 is drift, so
a job that mails on 1 alone stays quiet while the check never ran; mail on anything but 0, or on 2 as
well, and a weekly job on a home server or a Pi is enough to hear about it:

```bash
0 9 * * 1 cd ~/cleanyourtv && TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/<your tv>/debloat.txt
```

`TV_HOST` is read before any of that: a run that leaves it unset stops in `tools/tv.py` with its own
message and exits 2, the code for a check that never ran, so set it in the job line, as above, where
cron does not inherit it from your shell. A job on a computer where the tools' venv is gone answers 2
the same way, naming the line that builds it.

The job only gets an answer from a TV that keeps network ADB listening between runs and has
accepted "Allow USB debugging?" for the computer that runs it with "Always allow from this computer"
ticked: without the tick the TV asks again at every run, and with nobody there to accept, the run
exits 2. A port left listening is the one [Isn't ADB access a security hole?](faq.md#isnt-adb-access-a-security-hole)
says to close, since anything on the network can reach it. With ADB closed as described there,
every run exits 2: run the check by hand after an update instead, with ADB opened again as above.

## Putting it back with `--fix`

`--fix` reapplies the list to what drifted: it switches Home to the launcher the list does not
disable (pass a package as the second argument if you run a fork), then disables the listed packages
that came back, and reads the TV back to confirm both. It never writes a recovery record of its own,
because only the first run's record holds the state from before cleanup. When there is one, `--fix`
first adds to it what a second `tools/disable.sh` run would (names the list gained, and a package that
was not installed then and is installed and enabled now), so `tools/restore.sh` still returns the TV
to stock afterwards. Home is fixed first; if no launcher is left to take it, `--fix` changes nothing
and says so. It says so too when the launcher it expects on Home is installed but answers no HOME
activity, which is what a disabled launcher looks like: switching Home to whichever other launcher
still answers would only leave the next check reporting the same drift, so `--fix` prints the package
to turn back on (`pm enable --user 0 com.gathin.tvhome`) or points at `launcher/build-and-install.sh`,
and disables nothing.

It runs the same safety checks as `tools/disable.sh` before it disables anything, since an update is
the moment they matter again: it leaves setupwraith on while the saved Wi-Fi network belongs to it
(`FORCE_SETUPWRAITH=1` on Ethernet), leaves the packages under the HDMI/AV inputs on
(`TVINPUT_ALLOW=1` if you really want them off), leaves on the apps the TV opens its inputs and
Settings with (`HANDLERS_ALLOW=1`), and never takes Home to a vendor `FallbackHome` or a factory-test
app.
Each package it leaves on comes with the reason and exits 1, because the TV is not back to the list
until you deal with that one by hand.

## When the stock launcher stays Home on purpose

With `stock_home_redirect` the stock launcher can stay Home on purpose: the list leaves it out, the
install script ran with `STOCK_LAUNCHER=none`, Android keeps it as Home, and `HomeKeyService` sends
its home screen on to this launcher. On the Chromecast with Google TV 4K that setup matches the
folder's `debloat-keep-cast.txt`, not its `debloat.txt`, which disables setupwraith and the
screensaver pair the redirect setup keeps. On the Acer AR55AR2851UDPRO it is the folder's
`debloat.txt`. Check those lists with the stock launcher as the second argument. Without it the
check expects `com.gathin.tvhome` on Home, so every run reports Home as drift, and `--fix` tries to
move Home to it, which those TVs do not keep:

```bash
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/google-chromecast-gtv-4k/debloat-keep-cast.txt com.google.android.apps.tv.launcherx
TV_HOST=192.168.1.50 tools/venv/bin/python -I tools/check.py examples/acer-ar55ar2851udpro/debloat.txt com.google.android.tvlauncher
```

Leave the argument out where the stock launcher is meant to be off. Where the install script
disables it, as with the Chromecast's `debloat.txt` and the XGIMI MoGo 3 Pro list (there the
redirect only covers for firmware that turns it back on), the stock launcher on Home is drift, and
naming it as the second argument would hide that drift. Where the list disables it itself, as the
XGIMI MoGo 4's does, `check.py` refuses that argument with exit 2 and checks nothing: a launcher the
list disables cannot be the one Home stays on.

## Lists that disable the updater

Lists that also disable the updater get no updates at all. To install one, re-enable the updater on
the TV, let it update, run `check.py --fix`, and disable the updater again.

## When the update does not boot

Everything above assumes the update installs. There is a case where it does not: the TV downloads
it, reboots, and does not come up.

One report of that, [#4619](https://github.com/Gathin23/cleanyourtv/issues/4619), on a Xiaomi TV S
Pro 100 Mini LED 2025 (MiTV-MFFU0, `finch`, China firmware `OS3.0.115.0.UFFMATV`, HyperOS 3) cleaned
with `examples/xiaomi-mitv-mffu0/debloat.txt`, a list that keeps the updater on: the OTA to HyperOS 4
did not boot, and the set came back only after clearing the user data from the recovery menu. The
owner's way through it, and the part worth planning for, is a factory reset *before* the update: boot
the set, reset it, then take the update, which then completed.

The report names no package and carries no log, so nothing here says which line of a list did it, or
that a list did. A `pm list packages` and the `logcat` from a set that fails this way are what would
answer it, and the issue is the place to put them.

A factory reset costs the cleanup as well as the data: every package comes back, and a launcher this
repo installed is gone with it, so install it again and apply the list again afterwards. On this set
that means rebuilding under the allowlisted application id its folder's header describes. Where the
TV still answers over ADB after a failed update, `tools/restore.sh <list>` puts the system back
without the recovery menu, as [the restore page](restore.md) describes.

## A newer Android version

Cleanup does not change the version: `tools/disable.sh` only disables packages and the launcher is an
APK, so a TV stays on the Android release its firmware carries. An owner asking whether the set can be
moved to Android 8 or 9 ([#4625](https://github.com/Gathin23/cleanyourtv/issues/4625), a Realtek ATV on
7.1.1) is asking for firmware its manufacturer has to ship for that exact model, and what a vendor's
support page or update tool takes is the model and the build string, which `tools/tv.py --probe` prints.
Nothing in this repository flashes firmware, and a list leaves the updater alone unless its header says
otherwise, so a set that still receives updates takes them as usual (see above).

On a set below Android 8.0 (API 26) the launcher cannot be installed at all - the APK's `minSdk` is a
compile-time floor, not a setting - while the lists still apply wherever the firmware lets the shell
disable packages. The `INSTALL_FAILED_OLDER_SDK` bullet in [Troubleshooting](TROUBLESHOOTING.md) has the
two numbers to read before anything is changed.

## When the updater says the system is up to date

"Up to date" is what the vendor offered that unit, not the newest build another set of the same model
runs, so two TVs can sit on different builds and both be told there is nothing to install. One folder
here records it: [`examples/xiaomi-mitv-moor2`](../examples/xiaomi-mitv-moor2/debloat.txt) holds the
same MiTV-MOOR2 (venom, MediaTek) on `RTM5.220609.003.2674` and, as its fourth unit, on the older
`RTM5.220609.003.1917`, where the list went on unchanged and three of its lines were skipped because
that build does not ship those packages. [#4760](https://github.com/Gathin23/cleanyourtv/issues/4760)
is an owner of that model left on `.1917` by an updater that reports the software is up to date.

Nothing here changes which build a set is offered: a list only disables packages, so a unit its vendor
has not updated is not waiting on anything from this page. What is worth sending is the model, the
codename and the build, which `tools/tv.py --probe` prints as `ro.product.model`, `ro.product.device`
and `ro.build.display.id`: the three a vendor's support page and update tool ask for, and the three a
note for another unit of the same model needs.
