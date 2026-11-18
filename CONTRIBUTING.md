# Contributing to cybr-launcher

Thanks for helping out! A few things to know first.

## Before you start

- **Open an issue first** for anything bigger than a small fix, so we can agree on it before you spend time on it.
- **cybr-launcher is a ready-made, cyberpunk-inspired launcher**, inspired by [cybrcore](https://github.com/cybrcore). New work should fit that: customization options and extra features on top of [MinimalSF](https://github.com/DHIRAJ-J-S/MinimalSF_Launcher), without giving up the original's speed or restraint.
- **No internet, no trackers.** The app has no internet permission, ads, analytics or non-free libraries, and should stay that way.

## Reporting bugs

Use the [bug report form](https://github.com/Oni3xe/cybr-launcher/issues/new/choose). Include your cybr-launcher version, phone and Android version, and steps to reproduce.

## Building

Open the project in Android Studio, or run:

```bash
./gradlew assembleDebug
```

Java 17, compile and target SDK 36, minSdk 26. Release automation is not set up yet; see [.github/RELEASING.md](.github/RELEASING.md).

## Pull requests

- Keep each pull request to one change.
- Follow the style of the surrounding code (Kotlin, no new dependencies unless really needed: every library adds to the download size).
- Test on a real phone if you can, and say what you tested on.
- Update [CHANGELOG.md](CHANGELOG.md) under "Unreleased" if the change is visible to users.

By contributing, you agree that your work is released under the [MIT License](LICENSE).
