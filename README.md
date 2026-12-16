<p align="center">
  <img src="docs/tony-bear-bordered.png" width="280" alt="Tony Bear wearing headphones, the Bearmes app icon" />
</p>

<h1 align="center">Bearmes</h1>

<p align="center">
  <strong>A lightweight native Android home for your self-hosted Hermes web interface.</strong>
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-native-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" />
  <a href="https://github.com/tonytmbrlk/bearmes/releases/latest"><img alt="Release 1.2.1" src="https://img.shields.io/badge/release-1.2.1-111318" /></a>
  <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/license-MIT-blue" /></a>
</p>

Bearmes is a focused Kotlin and Android WebView shell for an existing Hermes deployment. It renders the real live Hermes interface and uses Hermes's own login flow—there is no independent API client, authentication system, relay, backend, or local model runtime.

> [!IMPORTANT]
> **Bearmes requires an existing Hermes installation.** It is a mobile client for Hermes's web interface, not a standalone Hermes distribution. Bearmes does not install or host Hermes, an operator, a model, or any backend service.

## Before installing Bearmes

You need:

- Hermes already installed and running on a computer or server
- The Hermes web interface reachable from the Android device over LAN, Tailscale, or another trusted network path
- The complete Hermes URL, including `http://` or `https://` and any custom port
- Any credentials required by that Hermes deployment

Without a reachable Hermes server, Bearmes has nothing to connect to. Server installation, network exposure, firewall rules, DNS, and Hermes authentication are configured outside this app.

## Features

- Named, saved Hermes environments with one-tap switching
- First-run server configuration for HTTPS or explicitly trusted HTTP URLs
- Tailscale MagicDNS names and custom ports
- Persistent WebView cookies, local storage, and login sessions
- Streaming web responses, audio playback, microphone/camera permission bridging
- Android file picker uploads and Download Manager downloads
- Back navigation, keyboard resize, system dark-mode propagation, and normal TLS validation
- Native connection failure screen with Retry and Change Server
- Native edge menu for switching environments, managing connections, reloading Hermes, or opening app settings
- Hermes identity verification through the server's `/api/health` contract
- Launcher icon and Android splash screen using the monochrome Tony Bear artwork

Tap the narrow **⋮** handle on the right edge from any Hermes page to switch or manage environments.

## How it works

Bearmes stores named server connections, verifies each Hermes health response, and opens the selected origin in a native WebView. Hermes remains responsible for the interface, authentication, conversations, privileges, and server-side behavior. WebView cookies and web storage persist across ordinary app restarts, environment switches, and updates. Existing single-server installations migrate automatically when upgraded.

The application intentionally stays small: one Android activity, one server verifier, AndroidX compatibility libraries, and no general-purpose application framework.

Current release: **1.2.1** (`versionCode 11`). Microphone recording is physically verified on a Samsung Galaxy S25 Ultra. Bluetooth behavior still requires device-specific testing and is not claimed as universally verified.

## Install the latest release

Download the signed APK from the [latest Bearmes release](https://github.com/tonytmbrlk/bearmes/releases/latest), open it on your Android device, and approve installation from that source when Android asks.

Installing a newer Bearmes APK over the existing app preserves saved environments, cookies, web storage, and login sessions because official releases use the same application ID and signing key. Do not uninstall the app or clear its storage when updating. Older signed APKs and their checksums remain available on the [complete Releases page](https://github.com/tonytmbrlk/bearmes/releases).

## Reproducible Linux build

Requirements:

- Linux with JDK 17 or newer
- Android SDK Platform 35
- Android SDK Build Tools 35.0.0
- `ANDROID_HOME` pointing to the Android SDK

```bash
./gradlew --no-daemon clean test assembleDebug
```

For a signed release, create a private keystore once:

```bash
keytool -genkeypair -v -keystore bearmes-release.jks -alias bearmes \
  -keyalg RSA -keysize 4096 -validity 10000
cp keystore.properties.example keystore.properties
```

Edit `keystore.properties`, then build:

```bash
./gradlew --no-daemon clean test assembleRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`. Never commit the keystore or `keystore.properties`; both are ignored by Git.

## Install a local build with ADB

Install the first build:

```bash
adb install app/build/outputs/apk/release/app-release.apk
```

Update later with an APK signed by the **same keystore** and the same application ID:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

`adb install -r` preserves saved environments, cookies, web storage, and login sessions. Back up the release keystore and its passwords; Android will reject an update signed with a different key.

## Security notes

HTTPS certificates are validated by Android's normal system trust store; Bearmes never bypasses certificate errors. Cleartext HTTP is accepted only after an explicit warning and app navigation/resource policy limits it to the configured host. Android WebView generally requires HTTPS for microphone access, even when the app permits a trusted HTTP server.

Bluetooth audio uses Android's normal media and input routing. It must be verified on physical hardware; the project does not claim device-specific Bluetooth behavior without that test.

Application data is excluded from Android backup. Release APKs, local SDK paths, build output, and signing material are excluded from version control.

## License

Bearmes source code and documentation are open source under the [MIT License](LICENSE).

The Tony Bear artwork and application icons are not covered by the MIT License. See [ARTWORK.md](ARTWORK.md) for the asset terms.
