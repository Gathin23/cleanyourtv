# SHARP 4T-M60Q6CA (LCD_xxSUFOCB7CA / CVTM648): Android 6.0

FXC/CVTE set on an MStar mooney board, sold in China. The ro.product.model property reports the
template string LCD_xxSUFOCB7CA; the retail model is 4T-M60Q6CA. The firmware build is MRA58K on
a user/release-keys build, so this is production firmware: ro.debuggable=0, ro.secure=1,
ro.build.type=user, and adb root is refused. There is no Google TV / GMS stack in the package
list at all, so nothing here assumes one.

Different firmware from the two other SHARP folders here:
[sharp-aquos-tve23a](../sharp-aquos-tve23a/debloat.txt) is Google TV 14 on MediaTek mt5889,
and [sharp-aquos-tve21f](../sharp-aquos-tve21f/debloat.txt) is a different Aquos build again.
This one carries a com.sharp.fxc.* / com.mstar.* / com.cvte.* layer instead of a
jp.co.sharp.av.* one, so it is its own folder rather than a second unit on a shared build.

Everything below is about system software. A unit's own user-installed apps are the owner's
business and are not part of this list.

## What the list disables

15 packages, in four groups: the FXC ad-delivery, usage-reporting and popup-push services; the
vendor user guide and screensaver; the AOSP screensavers and live wallpapers; and printing,
Exchange, Bluetooth MIDI, the one-time initialiser and the HTML viewer. The firmware updater is
in the list commented out, off on this set by the owner's choice.

## Applying it: ADB is off by default

ADB does not run on its own and nothing in this folder switches it on. To connect, open
com.android.settings on the TV, go to Developer options, and switch ADB debugging / network
debugging on yourself; this build has no Google TV settings app, so that app is the only place
the switch lives. When you are done, switch the same toggle back off: on this firmware the port
keeps listening across a reboot until the toggle goes off, so leaving it on means an open network
ADB port on the LAN.

## This repository's launcher cannot be installed here

The published launcher is minSdk 26 (Android 8), so `pm install` answers INSTALL_FAILED_OLDER_SDK on
this Android 6.0 (SDK 23) build ([#576](https://github.com/Gathin23/cleanyourtv/issues/576),
docs/TROUBLESHOOTING.md). Nothing in this folder puts a launcher on the set: it is the debloat half
only, applied from the stock home screen, and Home stays where the owner already has it. A fork that
lowers minSdk would need the four changes
[docs/devices/mtek-mk32cs1nb.md](../../docs/devices/mtek-mk32cs1nb.md) records for a lower-minSdk
build.

## Checked after applying

Rebooted on 2026-12-13 with the list applied. Every package stayed disabled, Home still opened
on the launcher this set uses as default, Wi-Fi reconnected on its own, and the remote's source
button still opened the input-source picker. The set has been in daily use through 2026-12-24:
every line stayed disabled and nothing had to be re-enabled.

## Stock launcher: keep it

Taking com.sharp.launcher3 out on this unit left the set hanging at boot certification. With it
back the set boots normally, so the stock launcher is deliberately left off the list. Worth
knowing before applying anything else on this firmware.

## The voice stack: kept here, but not a recommendation

Eight system packages are what the remote's voice key talks to:

| Package | What it is |
|---|---|
| com.iflytek.xiri | voice front end |
| com.iflytek.xiri2.system | voice engine |
| com.iflytek.xiri2.hal | mic hardware layer |
| com.iflytek.xiri2.fxc.sharp.iqy.search | voice search |
| com.sharp.fxc.voicecontrol.system.fxcxirivoice | vendor voice service |
| com.sharp.fxc.voicecontrol.action.voiceaction | voice key action |
| com.sharp.fxc.ai.voice | vendor voice feature |
| com.sharp.fxc.assistant | voice assistant |

They are kept on this set for one reason: the owner did not want the voice key on the remote to
stop doing anything. That is not an argument that keeping them is the better choice. A set whose
owner never presses the voice key has good reason to take them out, and the list names them as a
group for exactly that reader. None of them has been reboot-tested off on this unit, so if you do
try it, disable one at a time and reboot between each - the thing that breaks is usually the
pairing between the key and the service, not one package on its own.

## Other system software kept on purpose

- com.sharp.fxc.shortcut and com.mstar.tvsetting - the input-source picker and TV settings.
  Without them there is no way to change source with this remote.
- The TV signal chain (com.mstar.tv.service, com.mstar.android.providers.tv,
  com.cvte.tv.api.impl, com.cvte.tv.media, com.cvte.tv.player).
- Every factory menu (mstar.factorymenu.ui, com.cvte.fac.menu, com.cvte.yichang.factory.at) -
  read with dumpsys only, never launched.

com.oversea.aslauncher is named once, and only because it is the Home app on this unit: that is
why Home opens where it does after applying this list. It is user-installed software, recorded as
a fact about this set so the result above can be reproduced, and not a recommendation. No line in
the list touches it.

## The SHARP account and the stock launcher's streaming row

The stock launcher on this build is a content-partner build - the firmware ships it under
/system/app as FxcSharpLauncher_Youku - and the row it puts on Home is streaming content.
Sign-in and those tiles run on com.sharp.fxc.account (the SHARP sign-in that row uses),
com.sharp.home.resource (the content the launcher displays) and com.foxconn.fxcsprcservice (the
platform service behind them).

They stay on this unit for the same reason the stock launcher stays: the launcher has to remain
on this firmware (see the boot certification note above), and these are its pieces. A set that
does not use the streaming row the stock launcher offers may have good reason to take them out -
not tested on this unit, so if you try, disable one at a time and reboot between each.

## Looks like a candidate, not yet reboot-tested

What each one is, read off the components the firmware registers for it - none reboot-tested:

- com.sharp.fxc.newsetupwiz - the vendor first-run wizard: its steps, remote pairing, QR sign-in
  and the entitlement screens it walks through.
- com.mstar.android.setupwizard - the platform-side wizard, and the component that answers the
  "setup is finished" action.
- com.mstar.android.pppoe - PPPoE dial-up, with a boot receiver and a service that runs as the
  system uid; leave it if the set dials the line itself.
- com.mstar.bluetooth3dservice - the Bluetooth service behind 3D mode.
- com.android.captiveportallogin - the page Android shows for a Wi-Fi that asks for a web login.

None of these has been through a reboot test, so none is on the list. The two wizards sit on the
first-run path, so treat them as the risky pair.
