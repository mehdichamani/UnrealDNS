# UnrealDNS

**One-tap Private DNS (DNS-over-TLS) control for Android.**

UnrealDNS is a small, focused Android app and Quick Settings tile that lets you turn Android's built-in **Private DNS** on and off, switch between DNS-over-TLS providers, and test them — without digging through system settings. It uses [Shizuku](https://shizuku.rikka.app/) to read and change the system setting, and it has no runtime dependency on Termux, ADB, or a PC.

> ### ⚠️ UnrealDNS is **not** a VPN
> It does **not** create a tunnel, route your traffic, change your IP address, or bypass filtering. It only changes Android's own **Private DNS** setting (`private_dns_mode` / `private_dns_specifier`) to use the encrypted DNS-over-TLS resolver you choose. The large orange On/Off switch is just a familiar power control; everything happens through Android's native Private DNS feature.

## What is it for?

UnrealDNS is for choosing **which DNS resolver** your phone uses, securely and with one tap. Because the traffic itself is not tunnelled, it is lighter than a VPN — and for DNS-related problems it can actually be the better tool:

- **Sometimes better than a VPN:** when the problem is DNS resolution (slow lookups, blocked or tampered responses, ISP DNS hijacking), switching to a trusted DoT resolver fixes it without the overhead of a VPN connection.
- **Barely any battery impact:** there is no always-on tunnel, no background service, and no packet encryption overhead in the app — Android's native Private DNS does the work, and UnrealDNS only flips a system setting when you ask.
- **Returns healthy IP addresses:** a clean, trustworthy resolver gives you correct, up-to-date IP addresses for domains instead of stale, poisoned, or hijacked answers, which resolves login, loading, and connectivity issues in some services.

- Package: `io.github.mehdichamani.unrealdns`
- Developer: [Mehdi Chamani](https://github.com/mehdichamani)
- Repository: <https://github.com/mehdichamani/UnrealDNS>
- License: MIT

## Why UnrealDNS?

Android hides Private DNS under Settings → Network & Internet → Private DNS, and changing providers means typing hostnames by hand. UnrealDNS puts it one tap away:

- Flip Private DNS on/off from the Quick Settings shade.
- Keep a personal list of DoT providers and pick a default with a single tap.
- See whether the active provider is actually reachable and whether its TLS certificate is valid.
- Test every saved provider at once before switching.
- Full English and Persian interface, including RTL layouts.

## Features

- Orange / Blue / Navy dark theme with a large power toggle at the top.
- Bilingual English and Persian UI (follows the phone language by default, with a manual override in Settings). RTL layouts are supported.
- Quick Settings tile `DoT` with localized states: Off, On · provider, Applying…, Error, Checking…. Long-pressing the tile opens the app itself instead of the system App info screen.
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

Development uses two machines: a computer for editing (source of truth) and an Android phone with Termux for building, since the phone already has the build toolchain and `build/android.jar`. No JDK/Android SDK is needed on the computer.

```
computer (source of truth) ──rsync/ssh──▶ phone Termux (~/projects/UnrealDNS)
                                              │ ./build.sh (aapt2, javac, d8, apksigner)
                                              ▼
                                      build/UnrealDNS.apk
```

- `build-remote.sh` syncs the sources to the phone over SSH/rsync, builds there, and copies the APK back into `dist/`. Use `--host HOST` or `UNREALDNS_HOSTS="host1 host2"` to choose the SSH host(s); both LAN and VPN routes can be listed and the first reachable one is used.
- `build/android.jar` lives only on the phone and is excluded from sync.
- Machine-specific paths, SSH hosts, signing keystore location, and personal preferences belong in an optional `AGENTS.local.md` in the repository root (ignored by git); see `AGENTS.md` for the public project rules.

### Build and install from the computer

```sh
./build-remote.sh              # sync → build on phone → fetch dist/UnrealDNS-vX.Y.Z.apk
./build-remote.sh --install    # same, then install/update on the phone via rish
./build-remote.sh --host HOST
UNREALDNS_HOSTS="host1 host2" ./build-remote.sh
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
- `AGENTS.md` — project rules for developers and AI agents (plus optional local `AGENTS.local.md`)

## Releases

1. Bump `android:versionCode` and `android:versionName` in `AndroidManifest.xml`.
2. Update `README.md` if behavior changes.
3. Commit and push to `main`.
4. Create and push a tag: `git tag -a vX.Y.Z -m "UnrealDNS vX.Y.Z" && git push origin main --tags`.
5. The `Release` workflow builds the APK with the project keystore (GitHub Secrets) and publishes a public GitHub Release with the APK and `SHA256SUMS`.

Required repository secrets: `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`.
