# Continue watching

Continue watching adds a module card and a simple list of in-progress titles published to Android TV's Watch Next table. Each row shows the app's banner or icon, the title and the app name; OK resumes a title through its app; it does not autoplay. It has no telemetry and no network access.

![Continue watching on a TV](screenshot.jpg)

## Permissions

- `READ_TV_LISTINGS` — reads Watch Next rows. Grant it with `pm grant` (the install script does this).

It asks for no other permission: no `INTERNET`, nothing is sent off the TV. Row artwork is the source app's banner or icon, read locally from the TV.

There is no notification access, no background service, and no launcher edit.

## Build and install

With ADB available:

```bash
TV_HOST=<ip> addons/continue-watching/install.sh
```

To build only, run `gradlew assembleRelease` from `addons/continue-watching`.

Tested on TCL 55QM51L (Google TV 14, SDK 34).

## Undo

```bash
TV_HOST=<ip> addons/continue-watching/install.sh --uninstall
```

## Limits

Watch Next support depends on what apps publish and on future TV-provider changes. Rows show the app's banner or icon, not the title's own poster art.
