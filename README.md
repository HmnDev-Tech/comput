# Comput

Standalone Android console: ADB shell through **Shevery**, external **Termux**, and a built-in **PRoot Termux** — with a Material 3 Expressive UI.

[![APK Build](https://github.com/HmnDev-Tech/comput/actions/workflows/apk-build.yml/badge.svg)](https://github.com/HmnDev-Tech/comput/actions/workflows/apk-build.yml)

## Features

- **Console** — run commands as ADB shell (UID 2000) via the fresh [Shevery-API](https://github.com/HmnDev-Tech/Shevery-API) 14.7.0, or in the installed Termux app (RUN_COMMAND). History, macros, filtering, full-screen output.
- **Terminal** — private PRoot Linux environment bundled inside Comput: Bash, `pkg`, no separate Termux install. Packages and home files stay in the app.
- **Lab** — experimental tools: auto-`rish` sessions, scheduled macros (WorkManager), system dashboard, diagnostics report, quick settings shortcuts.
- **Guide** — in-app setup walkthrough for both modes.
- **Settings** — themes (system/light/dark/black night), dynamic color, seed palettes, reduced motion, app lock (biometric/credential), JSON export/import.

## ADB mode via Shevery

1. Install [Shevery](https://github.com/HmnDev-Tech/Shevery-API) and start it over ADB.
2. In Comput, tap **Grant via Shevery** and approve the permission dialog.
3. Comput negotiates `CAP_SHELL_EXEC` and runs commands through `IShizukuService.newProcess`.

Without Shevery the app still works with external Termux and the built-in terminal.

## Build

```bash
./gradlew testDebugUnitTest assembleDebug assembleRelease
```

Requirements: JDK 21, Android SDK with NDK `29.0.14206865` and build-tools `37.0.0` (installed automatically by CI). APKs are produced by GitHub Actions on every push; tag `vX.Y.Z` also publishes a GitHub Release with APKs and `SHA256SUMS.txt`.

Optional release signing: put `signing.properties` (see `signing.gradle`) next to `settings.gradle`, or configure the `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEYSTORE_ALIAS`, and `KEYSTORE_ALIAS_PASSWORD` repository secrets in CI. Without a custom key, both variants use Android's debug signing configuration. CI debug keys are temporary: configure a persistent signing key before distributing builds that must support in-place updates. Incomplete custom signing settings fail explicitly instead of silently changing the signing certificate.

## Project layout

| Path | Contents |
| --- | --- |
| `app/` | Application: console, terminal UI, Lab, Settings, Shevery bridge |
| `app/src/main/java/com/hamondev/comput/comput/` | Command engine, ADB/Termux executors, embedded rish, local terminal service |
| `terminal/` | Termux terminal module (vendored `upstream/` + prebuilt PRoot libs) |
| `native/comput/rish.c` | Standalone PIE rish relay compiled to `libcomput-rish.so` |
| `.github/workflows/apk-build.yml` | Test + debug/release APK + tagged release |

## Credits

- Terminal emulator core: [termux/termux-app](https://github.com/termux/termux-app) (GPL-3.0), vendored at `terminal/upstream`.
- Privilege client: [Shevery-API](https://github.com/HmnDev-Tech/Shevery-API) (MIT).
- UI language: Material 3 Expressive.

## License

[GPL-3.0](LICENSE) — see also [NOTICE](NOTICE) for third-party attributions.
