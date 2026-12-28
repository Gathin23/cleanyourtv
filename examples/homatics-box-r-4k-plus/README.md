# Homatics Box R 4K Plus

`debloat.txt` is the list, for the Box R 4K Plus (SEI804HM, device YYJ) on Android TV 14 build
`UKG3.250803.001.8963`, used with the stock Android TV launcher kept as Home. Its header has the details, the
remote buttons and how to close ADB again.

Another owner's first-session report on the same box, with the reference launcher as Home and paired Wireless
debugging, is in [docs/devices/homatics-box-r-4k-plus.md](../../docs/devices/homatics-box-r-4k-plus.md).

**Close ADB when you are done.** This unit accepted a new ADB key without the "Allow USB debugging?" prompt, so
while USB debugging is on, anyone on the network can get a shell on port 5555. Switch USB debugging off,
revoke the USB debugging authorisations, reboot, and check with `tools/adb-closed.py <tv ip>`.
