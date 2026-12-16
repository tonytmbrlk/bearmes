<p align="center">
  <img src="docs/tony-bear-bordered.png" width="280" alt="Tony Bear wearing headphones, the Bearmes app icon" />
</p>

<h1 align="center">Bearmes</h1>

<p align="center">
  <strong>The faithful Android shell for the self-hosted Hermes Webapp you already use.</strong>
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-native-7F52FF?logo=kotlin&logoColor=white" />
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white" />
  <a href="https://github.com/tonytmbrlk/bearmes/releases/latest"><img alt="Release 1.2.1" src="https://img.shields.io/badge/release-1.2.1-111318" /></a>
  <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/license-MIT-blue" /></a>
</p>

Bearmes is a focused Kotlin and Android WebView shell for an existing Hermes deployment. Instead of translating Hermes into a separate mobile-specific interface, it renders the real live Webapp from your server and uses that deployment's existing login flow. There is no independent API client, Bearmes account, authentication system, connector plugin, relay, backend, or local model runtime.

> [!IMPORTANT]
> **Bearmes requires an existing Hermes installation.** It is a mobile client for Hermes's web interface, not a standalone Hermes distribution. Bearmes does not install or host Hermes, an operator, a model, or any backend service.

## Why Bearmes when Hermes has an official mobile app?

Hermes now provides an official native mobile app, and it may be the better choice for native notifications and mobile-specific integrations. Bearmes intentionally serves a different preference: **keep the experience as close as possible to the Hermes Webapp already running on your workstation or server.**

- The screen is the actual live Hermes Webapp, not a separately implemented mobile interpretation of it.
- Webapp layout, themes, sessions, files, previews, audio, and read-aloud/TTS behavior stay aligned with the connected Hermes deployment as those features evolve.
- Bearmes connects directly to the Webapp URL and needs no separate mobile connector plugin or Bearmes service.
- Bearmes adds no account of its own. It supports the authentication already configured on the self-hosted Webapp, including local username/password setups that do not require a Bearmes or Nous cloud account.
- Multiple existing Hermes deployments can be saved and switched without creating a new local agent environment on the phone.

Bearmes is therefore best described as a lightweight, Webapp-faithful Android client. It is not intended to out-native the official app; it exists for people who prefer parity with their existing browser/desktop Webapp and the smallest possible client-side layer.

> [!NOTE]
> **Bearmes does not act as its own Hermes environment.** Its saved “environments” are only named connection bookmarks containing an existing server URL. Bearmes does not create or duplicate Hermes agents, profiles, sessions, models, tools, privileges, workspaces, themes, or server configuration. Selecting a connection simply opens that server's existing Webapp, preserving its one-to-one look, feel, settings, and workflow without adding a separate Bearmes-specific setup layer.

## Before installing Bearmes

You need:

- Hermes already installed and running on a computer or server
- The Hermes web interface reachable from the Android device over LAN, Tailscale, or another trusted network path
- The complete Hermes URL, including `http://` or `https://` and any custom port
- Any credentials required by that Hermes deployment

For the **recommended full-functionality setup**, you also need:

- A private or otherwise access-controlled path between the Android device and Hermes, such as a Tailscale tailnet, WireGuard, OpenVPN, ZeroTier, a corporate VPN, or another properly configured VPN
- Permission for the Android device to reach the Hermes host through that private network
- A valid `https://` endpoint provided by Tailscale Serve, a reverse proxy, or equivalent TLS termination
- Hermes Webapp authentication configured before adding the connection to Bearmes

Tailscale is one convenient option, not a Bearmes requirement. A self-hosted or port-forwarded VPN is also suitable when the VPN itself is securely configured and Hermes remains restricted to that private network. Full microphone support still requires HTTPS inside or in front of that VPN; a VPN does not turn an `http://` page into a browser secure context. If you choose Tailscale, complete the official [Install Tailscale](https://tailscale.com/docs/install) steps on both devices first, confirm they can see each other with `tailscale status`, and then continue to the Tailscale Serve example below.

Without a reachable Hermes server, Bearmes has nothing to connect to. Server installation, network exposure, firewall rules, DNS, and Hermes authentication are configured outside this app.

## Set up Hermes first

If you do not already have a working Hermes installation, follow the upstream [Hermes Agent Quickstart](https://github.com/NousResearch/hermes-agent/blob/main/apps/docs/content/en/getting-started/quickstart.mdx) and [Installation guide](https://github.com/NousResearch/hermes-agent/blob/main/apps/docs/content/en/getting-started/installation.md). On Linux, macOS, or WSL2, the standard command-line installation is:

```bash
curl -fsSL https://hermesagent.com/install.sh | bash
```

Complete `hermes setup`, choose a model provider, and verify that Hermes can answer a normal local chat before adding remote access or Bearmes. Bearmes connects to the gateway Webapp created by `hermes webapp`; the older standalone `hermes dashboard` and `hermes serve` commands are not the recommended backend for a new Bearmes setup.

### Make the Hermes Webapp reachable

Hermes listens only on the local machine by default. Remote browser access requires a sign-in provider as well as a reachable listener. The authoritative options and security details are in [Hermes Webapp Authentication](https://github.com/NousResearch/hermes-agent/blob/main/apps/docs/content/en/user-guide/features/webapp-auth.md).

> [!TIP]
> **Recommended full-functionality setup:** use a private tailnet or another configured VPN together with an `https://` Hermes URL. **Tailscale Serve** is the simplest documented example because it provides both tailnet-only reachability and HTTPS. WireGuard, OpenVPN, ZeroTier, a corporate VPN, or a self-hosted VPN are equally valid when paired with a trusted HTTPS reverse proxy or equivalent TLS endpoint. This preserves WebView features that require a secure context, including microphone capture.

Android's microphone permission and the webpage's security status are separate checks. Bearmes can grant Android permission, but it cannot override Chromium's secure-context requirement for `getUserMedia()`. Consequently, `http://<LAN-IP>:9120` and `http://<Tailscale-IP>:9120` cannot provide microphone recording even when the server and network are trusted. Only HTTPS—or loopback on the same physical device—satisfies that browser requirement. Bearmes intentionally does not weaken or bypass it.

For a trusted LAN or an existing private VPN, configure a Hermes username and password, then listen on the machine's network interfaces:

```bash
hermes webapp password --username admin
hermes webapp --host 0.0.0.0 --port 9120 --no-open
hermes webapp --status
```

Open `http://<hermes-host-lan-ip>:9120` from another device. If the host firewall is enabled, allow TCP port `9120` only from the trusted LAN or VPN—not from the public internet. This supports ordinary chat and many Webapp features, but it **does not support microphone capture** and cannot promise other secure-context browser APIs. Use it only for trusted local testing where those limitations are acceptable.

### Example: Tailscale Serve

Tailscale Serve is the primary example because it combines private remote access with HTTPS. It is not the only supported network design. This section assumes both devices are already connected to the same tailnet and the Hermes host appears in `tailscale status`. Then run on the Hermes host:

```bash
hermes webapp register --public-url https://<machine>.<tailnet>.ts.net
hermes webapp --host 127.0.0.1 --port 9120 --no-open
tailscale serve --bg 9120
hermes webapp --status
tailscale serve status
```

Use the resulting `https://<machine>.<tailnet>.ts.net` URL in Bearmes. Tailscale Serve remains private to devices and users permitted by the tailnet; do not substitute Tailscale Funnel unless you deliberately intend to publish Hermes to the public internet. See the current [Tailscale Serve documentation](https://tailscale.com/docs/features/tailscale-serve) for setup and access-control requirements.

For a reverse proxy, custom domain, or other HTTPS tunnel, register the exact external origin with `hermes webapp register --public-url https://hermes.example.com` and follow the upstream authentication guide. Never forward the raw Hermes port directly from an internet router. After manually editing Hermes `config.yaml`, restart the gateway because it reads Webapp settings at startup:

```bash
hermes gateway restart
```

Verify the final URL in an ordinary browser on the Android device before adding it to Bearmes. The login page should load, authentication should succeed, and `hermes webapp --status` should report the same address.

## Features

- Named bookmarks for existing Hermes servers with one-tap switching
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

Bearmes stores named server connections, verifies each Hermes health response, and opens the selected origin in a native WebView. A saved connection is only a URL bookmark—it is not a new Hermes environment or a copy of the remote one. Hermes remains solely responsible for the agents, profiles, interface, authentication, conversations, models, tools, privileges, workspaces, themes, and all other server-side behavior. WebView cookies and web storage persist across ordinary app restarts, connection switches, and updates. Existing single-server Bearmes installations migrate automatically when upgraded.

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

HTTPS certificates are validated by Android's normal system trust store; Bearmes never bypasses certificate errors. Cleartext HTTP is accepted only after an explicit warning and app navigation/resource policy limits it to the configured host. Network HTTP origins cannot use microphone capture: Chromium exposes `getUserMedia()` only in a secure context, regardless of the Android permission Bearmes grants. Use Tailscale Serve or another correctly configured HTTPS endpoint for full functionality.

Bluetooth audio uses Android's normal media and input routing. It must be verified on physical hardware; the project does not claim device-specific Bluetooth behavior without that test.

Application data is excluded from Android backup. Release APKs, local SDK paths, build output, and signing material are excluded from version control.

## License

Bearmes source code and documentation are open source under the [MIT License](LICENSE).

The Tony Bear artwork and application icons are not covered by the MIT License. See [ARTWORK.md](ARTWORK.md) for the asset terms.
