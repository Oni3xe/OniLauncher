# Contributing to OniLauncher

Thanks for your interest! OniLauncher is a small spare-time project, so please keep things simple.

## Before you start

- **Open an issue first** for anything bigger than a small fix, so we can agree on it before you spend time on it.
- **Fit the app.** OniLauncher is a fast, minimal launcher with a cyberpunk look, built on [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher) and [ChromeKit](https://github.com/Oni3xe/ChromeKit). New work should add to that without giving up speed or restraint.
- **No internet, no trackers.** The app has no internet permission, ads, analytics or non-free libraries, and it should stay that way.

## Reporting bugs

Use the [bug report form](https://github.com/Oni3xe/OniLauncher/issues/new/choose). Include your OniLauncher version, phone and Android version, and steps to reproduce.

## Building

```bash
git clone --recursive https://github.com/Oni3xe/OniLauncher.git
./gradlew assembleDebug testDebugUnitTest
```

JDK 17 or newer, compile and target SDK 36, minSdk 26. Colours, fonts and themes come from the ChromeKit submodule; see the README for the token commands. Release automation is not set up yet; see [.github/RELEASING.md](.github/RELEASING.md).

## Pull requests

- Keep each pull request to one change.
- Follow the style of the surrounding code (Kotlin, no new dependencies unless really needed: every library adds to the download size).
- Test on a real phone if you can, and say what you tested on.
- Update [CHANGELOG.md](CHANGELOG.md) under "Unreleased" if the change is visible to users.

By contributing, you agree that your work is released under the [GNU GPL v3.0](LICENSE).
