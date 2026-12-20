# Mangal's Control

A big-button Android remote for an LG DVD player, using the phone's built-in IR blaster.
Made for Dadu: every button is labelled, and the app switches between English and Hindi.

## What it does

- Power, Open/Close tray, Play, Pause, Stop, Previous/Next song, Rewind, Fast forward
- Repeat, Change voice (audio channel, handy for karaoke VCDs), Shuffle
- Type a song number (up to 999) and jump straight to it
- Menu, arrows, OK, Setup and so on, folded away because they only matter with a TV attached
- No internet, no ads, no accounts

Volume is not in the app. The Intex speaker has its own knob.

## Install on the phone

1. Copy `MangalsControl.apk` to the phone and tap it (allow "install unknown apps" if asked).
2. Open the app, scroll to **Player not responding?** and tap **1**, **2** or **3** until the disc tray
   opens or closes. The app remembers the one that works.

## Build

Needs only the Android SDK (platform 35 and build-tools 36.0.0) and a JDK on the PC.
No Gradle and no Android Studio.

```powershell
.\build.ps1
```

This produces `MangalsControl.apk`. Before each release, raise `--version-code` in `build.ps1` so the
new APK installs over the old one as an update.

### Signing key

`dadu.keystore` signs the app. It is **not** in this repo (see `.gitignore`), so keep a private backup.
An update only installs over the existing app if it is signed with the same key. If the key is lost,
the old app has to be uninstalled before a new one can be installed.

If `dadu.keystore` is missing, `build.ps1` creates a new one.

## How the IR codes work

`src/com/dadu/dvdremote/IrSender.java` sends NEC-style codes for LG DVD players (device 45 / 0x2D),
taken from [IRDB](https://github.com/probonopd/irdb) (`codes/LG/DVD Player/45,45.csv`).
LG models differ slightly in framing, which is what the three code sets cover:

| Code set | Leader | Address bytes |
|---|---|---|
| 1 | 4.5 ms (NECx) | 2D 2D |
| 2 | 9 ms (NEC) | 2D D2 |
| 3 | 9 ms (NEC) | 2D 2D |

## Files

- `src/com/dadu/dvdremote/MainActivity.java`: the screen, built in code (no layout XML)
- `src/com/dadu/dvdremote/IrSender.java`: IR codes and pulse patterns
- `res/`: app icon, button icons, app name in English and Hindi
- `build.ps1`: build script
- `preview.html`: a browser mock-up of the design
