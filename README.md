# UnrealDNS

Quick Settings tile and standalone manager for Android Private DNS (DNS-over-TLS), using [Shizuku](https://shizuku.rikka.app/) to read and change system settings. It does not depend on Termux or a PC at runtime.

- Package: `io.github.mehdichamani.unrealdns`
- Developer: [Mehdi Chamani](https://github.com/mehdichamani)
- Repository: <https://github.com/mehdichamani/UnrealDNS>
- License: MIT

## Features

- Orange / Blue / Navy dark theme with a large VPN-style power toggle at the top.
- Bilingual English and Persian UI (follows the phone language by default, with a manual override in Settings). RTL layouts are supported.
- Quick Settings tile `DoT` with localized states: Off, On · provider, Applying…, Error, Checking….
- Default provider is chosen with a check button on each provider card (no priority ordering):
  - selecting a default while Private DNS is on applies it immediately;
  - while Private DNS is off, the choice is saved until the next time it is turned on.
- On refresh, the app reads the phone's current Private DNS default and syncs the selected provider with it.
- After connecting, Ping latency and TLS certificate status are measured for the active provider, with a refresh button beside them.
- A lightning button above the provider list checks all providers over DoT (port 853) without changing any setting.
- Settings screen with manual apply (hostname, automatic/opportunistic, off), language override, and a short guide about the app and Shizuku.
- Branding screen with developer and project links.
- Launcher activity for granting Shizuku permission, refreshing the current DNS state, adding/editing/deleting providers, and importing/exporting the provider list as JSON.

## Requirements

- Android 7.0+ (minSdk 24)
- [Shizuku](https://shizuku.rikka.app/) installed and running (via ADB or root)
- Shizuku permission granted to `io.github.mehdichamani.unrealdns` from the app

## Download

Public releases are published on the [GitHub Releases page](https://github.com/mehdichamani/UnrealDNS/releases). Each tag `vX.Y.Z` triggers the `Release` GitHub Actions workflow, which builds a signed APK and attaches it with `SHA256SUMS`.

## How it works

Android does not allow ordinary apps to change Private DNS settings. UnrealDNS uses Shizuku to run:

```sh
settings get global private_dns_mode
settings get global private_dns_specifier
settings put global private_dns_mode hostname
settings put global private_dns_specifier <host>
```

- Mode `hostname` with specifier `<host>` enables Private DNS for the chosen provider.
- Mode `opportunistic` is Android's automatic Private DNS.
- Mode `off` disables Private DNS.

The app stores the provider list and the selected default provider in its own `SharedPreferences`. The Quick Settings tile remembers the last known state and does not poll the device in the background.

## Development setup

Development happens on the computer (`~/projects/UnrealDNS`); the phone is used for building and installing because it already has the Termux toolchain and `build/android.jar`. No JDK/Android SDK is installed on the computer.

```
computer (source of truth) ──rsync/ssh──▶ phone Termux (~/projects/UnrealDNS)
                                              │ ./build.sh (aapt2, javac, d8, apksigner)
                                              ▼
                                      build/UnrealDNS.apk
```

- SSH hosts from the computer to the phone: `s24-home` (LAN) and `s24-vpn` (WireGuard). `build-remote.sh` tries both automatically.
- `build/android.jar` lives only on the phone and is excluded from sync.

### Build and install from the computer

```sh
./build-remote.sh              # sync → build on phone → fetch dist/UnrealDNS-vX.Y.Z.apk
./build-remote.sh --install    # same, then install/update on the phone via rish
./build-remote.sh --host s24-vpn
```

On the phone directly (Termux):

```sh
cd ~/projects/UnrealDNS
./build.sh
```

The script reads signing credentials from `~/.ssh/secrets/android.env` and the keystore from `~/.ssh/secrets/android-release.p12`. Tool paths can be overridden with `ANDROID_JAR`, `AAPT2`, `D8`, `APKSIGNER`, and `JAVAC` (used by CI).

### Manual install

```sh
rish -c 'cp /sdcard/Download/UnrealDNS.apk /data/local/tmp/UnrealDNS.apk && cmd package install -r --user 0 /data/local/tmp/UnrealDNS.apk'
```

After installing, open **UnrealDNS**, grant Shizuku permission, and add the `DoT` Quick Settings tile.

## Project structure

- `src/io/github/mehdichamani/unrealdns/`
  - `MainActivity.java` — provider management, default selection, connection test, import/export, Shizuku permission UI
  - `SettingsActivity.java` — language, manual apply and guide
  - `BrandingActivity.java` — developer and project links
  - `AppLocale.java` — system/English/Persian locale handling
  - `ConnectionTester.java` — DoT TLS handshake latency and certificate validation
  - `DnsController.java` — Shizuku shell commands
  - `DnsState.java` — saved state and default provider
  - `ProviderStore.java` — provider list storage and JSON validation
  - `LocalizedException.java` — string-resource errors
  - `UnrealDnsTileService.java` — Quick Settings tile
- `res/layout/`, `res/drawable/`, `res/values/`, `res/values-fa/` — UI, theme and bilingual strings
- `branding/` — source SVGs for the app icon and adaptive foreground
- `build.sh` — local/CI build script (no Gradle)
- `build-remote.sh` — sync to phone, build there, fetch APK
- `.github/workflows/release.yml` — tag-triggered APK release
- `AGENTS.md` — project rules for developers and AI agents

## Releases

1. Bump `android:versionCode` and `android:versionName` in `AndroidManifest.xml`.
2. Update `README.md` if behavior changes.
3. Commit and push to `main`.
4. Create and push a tag: `git tag -a vX.Y.Z -m "UnrealDNS vX.Y.Z" && git push origin main --tags`.
5. The `Release` workflow builds the APK with the project keystore (GitHub Secrets) and publishes a public GitHub Release with the APK and `SHA256SUMS`.

Required repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
