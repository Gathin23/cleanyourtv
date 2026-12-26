---
name: sharp-tv
description: Talk to the SHARP TV over ADB, install the launcher and the prayer app on it, or put the TV back as it was. Use for any task that reads from, installs on, or restores the TV.
---

# The SHARP TV

Reading is fine; ask before every change to the TV. USB debugging is normally off: a refused connection is not a fault.
The owner turns it on with the steps in `sharp/README.md`.

```powershell
$env:TV_HOST = '<tv ip>'
tools\venv\Scripts\python.exe -I tools\tv.py "<shell command>"
$env:SKIP_BUILD = '1'; .\launcher\build-and-install.ps1 -TvHost <tv ip>   # installs the APK already built
```

**`sharp/`** installs both apps on this TV (`install.ps1`) and undoes everything (`restore.ps1`). `sharp/lists/` holds
the packages disabled on the TV. Both scripts also run against an emulator, if one is installed, with `TV_PORT=5581`
and `-TvHost 127.0.0.1`.
