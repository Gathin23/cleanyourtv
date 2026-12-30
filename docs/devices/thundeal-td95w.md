# Thundeal TD95W projector on Android 14

This unit reports `ADT-3` (API 34). Check the full build before applying advice for
another projector with the same model string. The build tested here was
`h727_evb1_A3-userdebug 14 UP1A.231105.001.A1 eng.hbs.20260701.104511`.

## Getting the remote's Home button to open CleanYourTV

The original Android Home was `com.htp.hui2/.HtpDefaultLauncher`. Even after
CleanYourTV became the default Home, the remote could still open
`com.zeasn.whale.saas`. Both stock launchers stayed enabled on this unit.

The working setup used `-StockLauncher none -HomeKeyService` with
[the Windows installer](../../launcher/build-and-install.ps1) and these
[theme settings](../../themes/README.md):

```json
{
  "columns": 7,
  "stock_home_redirect": "com.zeasn.whale.saas",
  "home_long_press_home": true
}
```

The optional Home helper uses Android accessibility. After a reboot, the stock
launcher appeared briefly, then CleanYourTV took focus. Wi-Fi reconnected on its
own. Pressing Home on the physical remote returned to CleanYourTV from an app,
and holding Volume Down still lowered the volume repeatedly.

## What stayed off after reboot

This was a one-day check on one unit. The following five packages stayed disabled
after reboot. Longer-term behaviour is untested.

| Package | Function |
| --- | --- |
| `com.htp.tools.tracker` | HTP tracker |
| `zeasn.open.technical.tv.store` | Zeasn app store |
| `cn.wps.moffice_i18n_TV` | WPS Office |
| `com.htp.app.music` | Stock music player |
| `com.htp.app.video` | Stock video player |

Google voice search, BJCast, Miracast and the HTP firmware updater stayed enabled.
VLC also stayed enabled because it declares a TV input service. Hiding its tile
in the launcher was enough to remove it from Home.

## VPN permission dialog

On this build Android could not resolve the VPN consent activity. Two VPN clients
failed at Connect without showing a permission prompt. One connected after its
VPN permission was granted separately. Both retained the permission after reboot.
