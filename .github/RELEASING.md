# Releasing

Release automation from upstream is not set up for this fork. The GitHub Actions workflow is disabled (`.github/workflows/release.yml.disabled`), and the helper scripts under `.github/release/` are inherited copies that are not used.

For now, build with `./gradlew assembleDebug`.
