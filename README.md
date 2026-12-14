# Bearmes

Bearmes is a small native Android WebView shell for a self-hosted Hermes web interface. It has no independent API client, authentication system, relay, backend, or model runtime.

## Features

- First-run server configuration for HTTPS or explicitly trusted HTTP URLs
- Tailscale MagicDNS names and custom ports
- Persistent WebView cookies, local storage, and login sessions
- Streaming web responses, audio playback, microphone/camera permission bridging
- Android file picker uploads and Download Manager downloads
- Back navigation, keyboard resize, system dark-mode propagation, and normal TLS validation
- Native connection failure screen with Retry and Change Server
- Native edge menu for changing servers, reloading Hermes, or opening app settings
- Hermes identity verification through the server's `/api/health` contract

Tap the narrow **⋮** handle on the right edge from any Hermes page to change servers.

## Reproducible Linux build

Requirements: JDK 17+, Android SDK Platform 35, Android SDK Build Tools 35.0.0, and `ANDROID_HOME` set.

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
./gradlew --no-daemon clean assembleRelease
```

The APK is written beneath `app/build/outputs/apk/`. Never commit the keystore or `keystore.properties`.

## Install and update without losing data

Install the first build:

```bash
adb install app/build/outputs/apk/release/app-release.apk
```

Update later with an APK signed by the **same keystore** and the same application ID:

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

`adb install -r` preserves the configured server, cookies, web storage, and login session. Do not uninstall the app or clear its storage. Back up the release keystore and its passwords; Android will reject an update signed with a different key.

## Security notes

HTTPS certificates are validated by Android's normal system trust store; Bearmes never bypasses certificate errors. Cleartext HTTP is accepted only after an explicit warning and app navigation/resource policy limits it to the configured host. Android WebView generally requires HTTPS for microphone access, even when the app permits a trusted HTTP server.

Bluetooth audio uses Android's normal media and input routing. It must be verified on physical hardware; the project does not claim device-specific Bluetooth behavior without that test.
