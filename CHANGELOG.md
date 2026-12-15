# Changelog

All notable changes to OniLauncher (formerly cybr-launcher and CyberLauncher) are listed here.

OniLauncher is based on [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher). For the history of the original app, see [its changelog](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher/blob/main/CHANGELOG.md).

## Unreleased

## 1.0.0 (first public release)

The first public release of OniLauncher, published on GitHub as v1.0.0. Versioning restarts at 1.0.0 (versionCode 11, so it still upgrades the 2.0.0 development builds in place; the package ID is unchanged and settings are kept). The release APK is signed with the new OniLauncher release key, so an older test build signed with another key has to be uninstalled before this one installs.

- Signed with the new OniLauncher release key
- R8 minify and resource shrinking are on again for release builds (they were turned off in the development builds)
- Theme sync: the other Oni apps now trust a launcher signed with the release key (ChromeKit v1.6.0 pins the release certificate)
- Theme sync: OniNotes is now allowed to read the shared photo wallpaper
- Theme sync: OniPlayer now receives the photo background. It was missing from the list of Oni apps allowed to read the shared photo, so OniPlayer fell back to its default wallpaper
- Theme sync: the shared photo wallpaper is only served to Oni apps whose package and signing certificate are on the allowed list
- ChromeKit v1.6.0 (tokens still 1.2.0): with Glass off, panels are opaque on top of the wallpaper instead of see-through. ChromeKit v1.5.3 before it changed nothing visible on the home screen, app drawer and settings
- The app is called OniLauncher everywhere: app name, About card ("Built on top: OniLauncher", "OniLauncher v1.0.0"), dialogs, messages and the accessibility description. The theme sync toggle reads "apply this theme to other Oni apps"
- ChromeKit v1.3.0 (tokens still 1.2.0): only real buttons pulse the header glitch
- Saved shortcuts and shortcut gestures are stored as JSON, so names with `|` or line breaks work. Existing saved shortcuts are converted once, and older shortcut gestures still work
- Shortcuts pinned from a work profile open in the work profile
- Sound bar: a phone that refuses the audio visualizer no longer retries it on every return home, and the half-created visualizer is released
- Settings: going back from a page no longer leaves that page's name in the main settings header
- Font import runs in the background and only replaces the current font once the new one is copied and checked
- Wallpaper: imports are capped at 50 MB, temporary files are always cleaned up, and overlapping rebuilds are handled safely
- New default wallpapers: each of the 11 themes has its own 1440x3200 wallpaper, the same with or without Glass (the separate glass and regular versions are gone). The other Oni apps get it through theme sync as before
- Wallpaper quality: the wallpaper is shown at the screen's real resolution instead of being stretched from about 1080px, and imported photos are stored large enough to cover the screen in portrait and landscape (up to 4096px, WebP quality 95, photo rotation respected on Android 9+). A photo imported before this update was saved at low resolution and stays blurry: import it again to get the sharp version
- Gestures: choosing a contact still works if the screen was rotated or Android closed the app while the picker was open
- Code cleanup with no behaviour change: shared default-launcher helper, unused code and resources removed, home-screen state no longer triggers a full re-apply

## Before 1.0.0 (development builds)

- Project renamed to OniLauncher (repository [Oni3xe/OniLauncher](https://github.com/Oni3xe/OniLauncher)); chromekit is now [ChromeKit](https://github.com/Oni3xe/ChromeKit). The package ID `com.oni3xe.cybrlauncher` is unchanged, so installs upgrade in place
- Licence changed from MIT to the GNU GPL v3.0. MinimalSF's MIT notice is kept in NOTICE.md
- Small code cleanup: unused imports and helpers removed, no behaviour change
- Button style and size (Settings → appearance): Classic, Terminal or Segmented, and Regular or Compact. The launcher's own default is Segmented at Regular size; a stored choice wins. Home, settings and dialogs use it immediately, and "apply this theme to other cybr apps" publishes `button_style` and `button_size` on the existing theme row. Segmented merges a row of adjacent buttons (the home bar, dialog button rows, the action bar) into one strip
- Settings and gestures use chromekit's `HudGlitchHeader`: a straight 1dp frame line as the header's bottom border, scanlines only on the header, an idle secondary scan line, and the full burst when a button or the title is pressed. Home has no header divider; the clock bursts only when MUSIC is pressed, with the band slice and the secondary split and no background flash. A fresh install starts with the appearance glitch overlay off (type, strength and frequency stay seeded). chromekit pinned to the merge of chromekit #9 (`cb5b12a`)
- Todo: a chevron at the right of the todo header (the count sits just left of it) collapses and expands the list (remembered); the + reads [ add task ]. The add-task popup opens straight above the keyboard without moving, over a strong blur (a stronger dim below Android 12). While the keyboard is up, the todo and bottom bar hide
- "Open keyboard on home" is off by default; installs still on the old default switch to off, an explicit choice is kept
- Settings: the item slates have no shadow; the screen frame keeps its inward glow (now the chromekit screen-frame shadow)
- Todo: tasks are added from a `+` under the list, in a centred popup with an "important" checkbox; the home todo no longer moves up with the keyboard
- Background image: none (pure black), theme colour, default wallpaper or import; every theme's background is a very dark tint of its colour (CHOPPER: a slate with darker panels). Existing installs keep an imported photo, otherwise get the default wallpaper. Shared with the other cybr apps along with the theme
- Media controls position (Appearance): below apps (default), below the search bar in the same frame, or a popup from the music button
- Shadow: no bright edge line, a brighter start and a slightly wider fade; the search bar and the settings screen frame glow too, and the settings panels glow on the sides as well. The todo, media and search panels use the theme surface in normal mode, never black
- chromekit 1.2: pick one of 11 themes by code name in Settings > appearance (KATANA, PHANTOM, EMBER, ICEBREAKER, SAKURA, MATRIX, NEON, SODIUM, GHOST, NOMAD, CHOPPER), with a Glass toggle (frosted, see-through panels with a light hairline) and a Shadow toggle (a glow in the theme colour). The per-colour palette pickers are gone; existing installs move to KATANA once
- Each theme has a bundled default wallpaper, a glass and a regular version, used unless you chose your own photo. Blur, opacity and noise stay; noise is gentler (100% is about a fifth of the old strength, default 10%)
- Every cut corner comes in a pair, top-start and bottom-end (mirrored in RTL): 6dp on dialogs, menus, toasts, the search bar, the todo + nav frame and square icons; 10dp on the settings screen frame, the settings panels and the media panel
- Home: the todo panel and the bottom nav share one frame with a separator line, as wide as the search bar and the media panel; with todo off the frame holds the nav alone. Frosted glass in glass mode
- Shadow is smooth (no visible steps), narrower and subtler (chromekit). With Shadow off nothing is drawn around panels, glass or not. Glass no longer turns frames and separators grey; panels sit at the same distance from the edges in every theme and mode
- Settings: no `[ ... ]` menu; the source links are in a new ABOUT section, side by side. Icons, the app list and the font moved to Appearance. Panels use the theme surface in normal mode; the list has a cut line at the top and the bottom; in glass mode the main panel has its own lighter, less blurred background
- The search bar is always at the top: the bottom position option is gone (the old setting is cleared)
- Icon shapes are rounded square, circle and square (square takes the panel cut). Original and squircle move to rounded square. Icon artwork no longer spills past round frames
- Icon tint, icon frame and sound bar colours follow the theme unless you set one
- "apply this theme to other cybr apps" shares the theme, Glass, Shadow and wallpaper with the other cybr apps through a read-only provider (no new permission, no writes)
- cybrcore UI standard 1.1: new defaults for task text (`#B8B3B6`) and border (`red.dim` `#B34A51`); the app list stays red. Body, secondary text, fields, dividers and press states use fixed tokens. Colours you picked yourself are kept
- Every press uses the cybrcore press state: solid red with a black label, held at least 140 ms, then a short phosphor fade, with a keyboard-tap haptic (no new permission). App list rows now follow it too
- Dialogs: black fill, red frame with one chamfered corner, `// TITLE` header, one row of `[ BUTTONS ]`; destructive confirms read `[ ! LABEL ]`, input errors read `!!` in magenta
- No white anywhere: theme controls are red, the text cursor is a cyan block, selection is cyan
- App icons get the cybrcore 1.1 chamfer: one 45° 6dp cut at the top-start corner, on every app and every icon shape; the icon frame follows the cut
- Settings follows cybrcore 1.1: `// SETTINGS` header with the page in cyan, rows grouped in chamfered panels with section labels, 64dp list rows (text titles, cyan values, `[x]` / `[ ]` toggles), and one bottom bar `[ BACK ] [ ... ]` whose menu jumps to the other pages, gestures and the source links. Settings uses token colours only, in Rajdhani and JetBrains Mono; the font row previews your chosen font. Every setting and its stored value is unchanged
- Gestures, and the dialogs and messages opened from Settings and Gestures, follow cybrcore 1.1 too: the same header, chamfered panel rows and `[ BACK ] [ ... ]` bar; dialogs there use token colours and Rajdhani; messages are cybrcore toasts above the bar (`> ` in cyan, `!!` in magenta for errors). A tapped toggle keeps its new colour after the press (#21)
- JetBrains Mono is bundled as the data font and the "mono" option; important todos read `! ` in red
- Renamed the app from CyberLauncher to cybr-launcher: package ID `com.oni3xe.cybrlauncher`, repository Oni3xe/cybr-launcher (now [Oni3xe/OniLauncher](https://github.com/Oni3xe/OniLauncher)). It installs as a separate app, so uninstall the old CyberLauncher first; its settings don't carry over
- Version 2.0.0 (versionCode 9). The new application id cannot upgrade 1.3.2 in place, so this is a major version and the version code is one higher than 8
- Denying microphone access leaves the sound bar off, with an explanation. Audio is still only analysed on the device for the visualizer and is never recorded or sent
- Credits, license, and repository links now use Oni3xe
- Hex colour pickers for the palette, including an options colour
- Icon shape, tint, and a coloured frame
- Background image, with opacity, blur, and noise, plus a bundled default wallpaper
- Bundled Rajdhani fonts and new colour / type defaults
- Pinned favourites: long-press to pin or unpin, up to five, with a label toggle
- Sound bar visualizer: show/hide, colour, and height. Audio is analysed on the device only and is never recorded or stored
- Hyprland-style media pop-up: a chamfered panel with transport controls, opened from a music button in the bottom nav
