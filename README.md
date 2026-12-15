# OniLauncher

A fast, minimal Android launcher with a cyberpunk HUD look. Type to launch, swipe for gestures, and dress it up with themes, glass panels and a live sound bar.

OniLauncher is the first app of the **Oni suite**, a set of Android apps built on [ChromeKit](https://github.com/Oni3xe/ChromeKit). They share one design system, inspired by cyberpunk and by [Cybrcore](https://github.com/cybrcore) ([cybrdots](https://github.com/cybrcore/cybrdots), their Hyprland dotfiles), so a theme you pick in the launcher can follow you into the other apps.

## Screenshots

**Glass**: frosted panels over the theme wallpaper.

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/screenshots/glass-home.webp" alt="Home screen with glass panels" width="180"><br><sub>Home</sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/glass-music.webp" alt="Home with the sound bar and media panel" width="180"><br><sub>Music</sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/glass-drawer.webp" alt="All apps drawer" width="180"><br><sub>App drawer</sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/glass-settings.webp" alt="Settings with glass panels" width="180"><br><sub>Settings</sub></td>
  </tr>
</table>

**Themes**: one tap recolours the whole launcher.

<table>
  <tr>
    <td align="center" width="25%"><img src="docs/screenshots/theme-pink.webp" alt="Pink theme" width="180"><br><sub>Pink</sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/theme-green.webp" alt="Green theme" width="180"><br><sub>Green</sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/theme-cyan.webp" alt="Cyan theme" width="180"><br><sub>Cyan</sub></td>
    <td align="center" width="25%"><img src="docs/screenshots/theme-orange.webp" alt="Orange theme" width="180"><br><sub>Orange</sub></td>
  </tr>
</table>

## Install

Download the latest APK from the [GitHub releases page](https://github.com/Oni3xe/OniLauncher/releases/latest), then open it on your Android device to install (Android may ask you to allow installs from your browser or file manager).

## Features

Everything from [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher) (type-to-launch search, gestures, todo list, hidden apps, keywords), plus:

- **11 themes** (KATANA, PHANTOM, EMBER, ICEBREAKER, SAKURA, MATRIX, NEON, SODIUM, GHOST, NOMAD, CHOPPER), each with its own wallpaper
- **Glass** (frosted panels over the wallpaper) and **Shadow** (a neon glow)
- **Button styles**: classic, terminal or segmented, in regular or compact size
- **Header glitch**: scanlines with a short burst when you press a button (just the scanlines with reduced motion)
- **Icons**: rounded square, circle or chamfered square, with tint and frame
- **Background**: your own photo, the theme wallpaper or plain black, with blur, opacity and noise
- **Pinned favourites**: up to five, with an optional label
- **Sound bar** visualizer and a **media panel** with playback controls
- **Theme sync**: share your theme with the other Oni apps through a read-only provider (no extra permission)

## Privacy

No internet permission, no ads, no analytics. Optional permissions are asked for only when you turn on the feature that needs them:

- **Notification access**: lets the media panel show and control what's playing
- **Microphone (`RECORD_AUDIO`)**: Android requires it for the sound bar to read the system audio levels. Audio is analysed in memory on the device for the bars. It is never recorded, stored or sent. Deny it and the sound bar simply stays off
- **Usage access** and the **accessibility** lock gesture work as in MinimalSF

## Build

Current version: **1.0.0**, the first public release ([changelog](CHANGELOG.md)).

Requirements: JDK 17 or newer, Android SDK 36. Runs on Android 8.0+ (minSdk 26).

```bash
git clone --recursive https://github.com/Oni3xe/OniLauncher.git
cd OniLauncher
./gradlew assembleDebug        # APK in app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # unit tests
```

Already cloned without `--recursive`? Run `git submodule update --init` to fetch ChromeKit.

### How ChromeKit fits in

ChromeKit is a git submodule at [`chromekit/`](chromekit), pinned to v1.6.0. It provides the design tokens, the themes, the bundled fonts (Rajdhani and JetBrains Mono) and shared UI pieces. A few files are generated from it and should not be edited by hand:

```bash
python3 chromekit/tools/gen_tokens.py --config chromekit.json --root .            # regenerate
python3 chromekit/tools/gen_tokens.py --config chromekit.json --root . --check    # verify
python3 chromekit/tools/check_standard.py --config chromekit.json --root .        # design rules
```

[`chromekit.json`](chromekit.json) lists the generated files. CI runs both checks.

## About this project

OniLauncher is a spare-time project I use to learn programming and GitHub project management. I test every build on my own phone. Issues and ideas are welcome.

## Credits

- [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher) by Dhiraj J S: the launcher OniLauncher is built on (MIT)
- [Cybrcore](https://github.com/cybrcore): the design inspiration
- [Rajdhani](https://fonts.google.com/specimen/Rajdhani) by Indian Type Foundry and [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) by JetBrains, both under the [SIL Open Font License 1.1](app/src/main/assets/fonts/rajdhani/OFL.txt)

## License

OniLauncher is free software under the [GNU General Public License v3.0](LICENSE). It includes code from MinimalSF under the MIT License; that notice is kept in [NOTICE.md](NOTICE.md).

The OniLauncher name and logo are not covered by the licence. If you publish a fork, please give it a different name and icon.
