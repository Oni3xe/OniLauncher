# Changelog

All notable changes to cybr-launcher are listed here.

cybr-launcher is based on [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher). For the history of the original app, see [its changelog](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/blob/main/CHANGELOG.md).

## Unreleased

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
