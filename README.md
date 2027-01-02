# Ruai

**Where your games gather.** An Android game library and launcher that keeps track of what you play and for how long.

Status: **0.2.1-alpha**. Features and UI may still change. Tested mainly on one phone.

> *Ringkasnya:* Ruai adalah rak untuk semua game di HP kamu, dari app Android sampai ROM emulator, lengkap dengan catatan waktu main.

## Features
- One library for Android games and emulator games, as icons or 2:3 covers
- Play time per game, with an All Time / year / month / day / custom range dashboard
- Play Again shortcut for the last game launched from Ruai
- Filters by platform, tag and status; hidden vault
- Detects renamed game files and keeps their data
- Local backup and restore, optional cover download
- English and Indonesian, dynamic wallpaper colors

## Supported emulators
| Emulator | Support |
|---|---|
| PCE.emu | Full |
| PPSSPP | Full |
| Dolphin | Full |
| JL-Mod (J2ME) | Full |
| Lemuroid | Not available for now: per-game launch needs a helper that is not part of Ruai yet |

Ruai does not include any game, ROM or emulator. Use files you are allowed to use.

## Requirements and permissions
Android 11 or newer.

| Permission | Why |
|---|---|
| All files access | Find emulator game files |
| Usage access | Record play time |
| Internet | Download cover art when you ask for it |

Play time is recorded from the moment Ruai starts tracking; earlier play is not known.

## For game developers
Ruai lists an Android app automatically when it declares itself as a game:

```xml
<application android:appCategory="game">
```

Apps without it can still be added by hand with the + button.

## Building
Requires JDK 17 and Android SDK 35.

```
./gradlew testDebugUnitTest
./gradlew assembleRelease
```

Without a release key configured, the release build is signed with the debug key. Do not distribute such a build.

## The name
*Ruai* is the Bornean great argus pheasant, and also the shared gallery of an Iban longhouse where people gather. The logo is drawn from the shape of the bird's tail during its courtship display.

## License
Copyright (C) 2026 an29

The source code is licensed under the **GNU General Public License v3.0 only**. See `LICENSE`. This program comes without any warranty.

The name **Ruai** and the Ruai logo (including `ic_fg.xml` and `ic_mono.xml`) are **not** covered by that license. All rights reserved. Modified versions must use their own name and logo.

## Third-party
- AndroidX and Jetpack Compose libraries, Apache License 2.0
- Cover file name lists in `app/src/main/assets/thumbs` and cover downloads come from [libretro-thumbnails](https://github.com/libretro-thumbnails). Cover art belongs to its respective owners
- Product and game names are trademarks of their owners. Ruai is not affiliated with them
- The file name lists and cover art are not covered by Ruai's GPL license; libretro-thumbnails does not state a license for them
