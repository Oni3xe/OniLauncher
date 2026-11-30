# Cybr-Launcher

A ready-made, cyberpunk-inspired Android launcher. Built on top of [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher) by Dhiraj, and heavily inspired by the folks at [cybrcore](https://github.com/cybrcore), who make insane Hyprland stuff.

This is a fork: the original's type-to-launch search, gestures, todo list, and the rest of the MinimalSF feature set are unchanged, and documented upstream.

<table>
  <tr>
    <td align="center" valign="top" width="25%"><img src="docs/screenshots/home.webp" alt="Home screen" width="200"><br>Home</td>
    <td align="center" valign="top" width="25%"><img src="docs/screenshots/all_apps.webp" alt="All apps grid" width="200"><br>All apps</td>
    <td align="center" valign="top" width="25%"><img src="docs/screenshots/long_press_menu.webp" alt="Long-press menu" width="200"><br>Long-press menu</td>
    <td align="center" valign="top" width="25%"><img src="docs/screenshots/settings.webp" alt="Settings" width="200"><br>Settings</td>
  </tr>
</table>

## Credits

- [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher) by Dhiraj J S — the app this is built on
- [cybrcore](https://github.com/cybrcore) — Hyprland rice and aesthetic inspiration
- Oni3xe — customization and the features below

### Fonts

Both fonts are bundled unmodified under the [SIL Open Font License 1.1](https://openfontlicense.org):

- [Rajdhani](https://fonts.google.com/specimen/Rajdhani) by Indian Type Foundry — UI font. Licence: [`app/src/main/assets/fonts/rajdhani/OFL.txt`](app/src/main/assets/fonts/rajdhani/OFL.txt)
- [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) 2.304 by JetBrains — data font (clock, search, readouts, the "mono" font option). Licence: [`app/src/main/assets/fonts/jetbrains-mono/OFL.txt`](app/src/main/assets/fonts/jetbrains-mono/OFL.txt)

## UI standard

Cybr-Launcher follows chromekit, version pinned in [`chromekit.version`](chromekit.version) (1.2.0): dark only, one of chromekit's 11 themes (KATANA by default), with optional Glass and Shadow; primary-colour commands, secondary-colour selection and readouts, `red.dim` frames, every cut on two opposite corners (top-start and bottom-end; 6dp controls, 10dp panels), square HUD controls with a latched press. Colours come from the theme, not per-colour pickers.

- The tokens, generator, checker and bundled fonts come from [chromekit](https://github.com/Oni3xe/cybr-chromekit), a git submodule at `chromekit/` pinned to a tag (`git submodule update --init` once per clone). `chromekit/tokens/tokens.json` is the approved tokens file; `python3 chromekit/tools/gen_tokens.py` regenerates `chromekit/Tokens.kt`, `chromekit/theme/Themes.kt` (from `chromekit/tokens/themes.json`) and `res/values/chromekit_tokens.xml` from it per `chromekit.json`; never edit those by hand. The fonts merge in from `chromekit/fonts` (see `app/build.gradle`).
- CI runs chromekit's reusable `chromekit-check` workflow: `gen_tokens.py --check` (generated files match the pinned tokens) and `chromekit/tools/check_standard.py` (no raw colour hex outside the tokens, no white text, bundled mono, no wrapping buttons, no shadow glows).
- Theme sync: with "apply this theme to other cybr apps" on, the read-only `ThemeProvider` (authority `com.oni3xe.cybrlauncher.chromekit.theme`, chromekit's `LauncherThemeContract`) shares the theme, Glass, Shadow, wallpaper, button style and button size. It adds no permission and refuses every write; your own photo is only served to apps signed with the same key. The launcher's own unstored button style is Segmented (Regular size); a stored choice wins.
- Shared components live in `app/src/main/java/com/oni3xe/cybrlauncher/chromekit/`: `HudButton`, `HudActionRow` and the `HudPress` press state (140 ms latch, phosphor step-off, `KEYBOARD_TAP` haptic, which needs no vibrate permission).

## Philosophy

Make a ready-made cyberpunk-inspired launcher, inspired by cybrcore. Add customization options, and build extra features on top of MinimalSF, without giving up the original's speed or restraint.

## Added features

- chromekit themes: 11 code-named themes (KATANA, PHANTOM, EMBER, ICEBREAKER, SAKURA, MATRIX, NEON, SODIUM, GHOST, NOMAD, CHOPPER), Glass (frosted panels over the wallpaper) and Shadow (a neon glow drawn in strokes)
- Icon shape (rounded square, circle, or square with the panel cut), tint, and a coloured frame
- Background image, with opacity, blur, and noise, plus a bundled default wallpaper per theme (a glass and a regular version)
- Bundled Rajdhani and JetBrains Mono fonts, and the chromekit 1.2 type defaults
- Pinned favourites: long-press to pin or unpin, up to five, with a label toggle
- Sound bar visualizer: show/hide, colour, and height. Audio is analysed on the device only and is never recorded, stored, or sent
- Hyprland-style media pop-up: a chamfered panel with transport controls, opened from a music button in the bottom nav

## Install / build

Java 17 (CI runs the build on Temurin 21), compile and target SDK 36, minSdk 26 (Android 8.0+).

```bash
./gradlew assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. You can also open the project in Android Studio and run it on a device or emulator.

Two optional permissions are requested only when you turn the related features on:

- **Notification access** — so the media pop-up can read what's playing and control it
- **Microphone (`RECORD_AUDIO`)** — so the sound bar can read system audio levels. See below

Other optional permissions (usage access, accessibility lock, and so on) are the same as in [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher).

## Sound bar and the microphone

`RECORD_AUDIO` is in the manifest because Android only allows `android.media.audiofx.Visualizer` to read the mixed output (audio session 0) when that permission is granted. The app asks for it when you turn **show sound bar** on in Settings, not when the launcher starts. Cancel or deny, and the sound bar stays off. The settings screen says why. If you later revoke the permission, the home screen turns the sound bar off and says the same thing. It does not ask again on its own, and it does not substitute an animation.

What the code does with the access: `SoundBarView` takes short FFT snapshots and turns them into bar heights in memory. The waveform callback is empty. There is no `AudioRecord` or `MediaRecorder`, audio is not written to a file, and the app has no internet permission. Audio is only analysed on the device for the visualizer. It is never recorded, stored, or sent anywhere. If the visualizer cannot be created even with permission (some devices refuse session 0), the bars fall back to a local animation that does not read audio.

## License

[MIT](LICENSE). The original copyright (c) 2026 Dhiraj J S is retained. Modifications are (c) 2026 Oni3xe.
