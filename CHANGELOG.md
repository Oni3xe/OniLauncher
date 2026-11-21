# Changelog

All notable changes to cybr-launcher are listed here.

cybr-launcher is based on [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher). For the history of the original app, see [its changelog](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/blob/main/CHANGELOG.md).

## Unreleased

- cybrcore UI standard 1.1: new defaults for task text (`#B8B3B6`) and border (`red.dim` `#B34A51`); the app list stays red. Body, secondary text, fields, dividers and press states use fixed tokens. Colours you picked yourself are kept
- Every press uses the cybrcore press state: solid red with a black label, held at least 140 ms, then a short phosphor fade, with a keyboard-tap haptic (no new permission). App list rows now follow it too
- Dialogs: black fill, red frame with one chamfered corner, `// TITLE` header, one row of `[ BUTTONS ]`; destructive confirms read `[ ! LABEL ]`, input errors read `!!` in magenta
- No white anywhere: theme controls are red, the text cursor is a cyan block, selection is cyan
- App icons get the cybrcore 1.1 chamfer: one 45° 6dp cut at the top-start corner, on every app and every icon shape; the icon frame follows the cut
- Settings follows cybrcore 1.1: `// SETTINGS` header with the page in cyan, rows grouped in chamfered panels with section labels, 64dp list rows (text titles, cyan values, `[x]` / `[ ]` toggles), and one bottom bar `[ BACK ] [ ... ]` whose menu jumps to the other pages, gestures and the source links. Settings uses token colours only, in Rajdhani and JetBrains Mono; the font row previews your chosen font. Every setting and its stored value is unchanged
- Gestures, and the dialogs and messages opened from Settings and Gestures, follow cybrcore 1.1 too: the same header, chamfered panel rows and `[ BACK ] [ ... ]` bar; dialogs there use token colours and Rajdhani; messages are cybrcore toasts above the bar (`> ` in cyan, `!!` in magenta for errors). A tapped toggle keeps its new colour after the press (#21)
- JetBrains Mono is bundled as the data font and the "mono" option; important todos read `! ` in red
- Renamed the app from CyberLauncher to cybr-launcher: package ID `com.oni3xe.cybrlauncher`, repository [Oni3xe/cybr-launcher](https://github.com/Oni3xe/cybr-launcher). It installs as a separate app, so uninstall the old CyberLauncher first; its settings don't carry over
- Version 2.0.0 (versionCode 9). The new application id cannot upgrade 1.3.2 in place, so this is a major version and the version code is one higher than 8
- The app is named cybr-launcher (`com.oni3xe.cybrlauncher`). An existing install will not upgrade in place, because the application id changed
- Denying microphone access leaves the sound bar off, with an explanation. Audio is still only analysed on the device for the visualizer and is never recorded or sent
- Credits, license, and repository links now use Oni3xe
- Hex colour pickers for the palette, including an options colour
- Icon shape, tint, and a coloured frame
- Background image, with opacity, blur, and noise, plus a bundled default wallpaper
- Bundled Rajdhani fonts and new colour / type defaults
- Pinned favourites: long-press to pin or unpin, up to five, with a label toggle
- Sound bar visualizer: show/hide, colour, and height. Audio is analysed on the device only and is never recorded or stored
- Hyprland-style media pop-up: a chamfered panel with transport controls, opened from a music button in the bottom nav
