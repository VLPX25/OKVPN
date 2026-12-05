# OKVPN

**OKVPN** is an open-source, zero-configuration WireGuard VPN client for Android engineered for privacy, minimal overhead, and transparent client-side cryptography.

Built natively in Kotlin with Jetpack Compose and the official `wireguard-android` Go backend, OKVPN eliminates the need for accounts, subscriptions, or manual `.conf` file imports while enforcing a strict client-side no-logs architecture.

---

## Architecture & Security Model

OKVPN operates without a centralized user database or proprietary control plane:

1. **Client-Side Key Generation:** Upon initial connection or manual identity reset, a `Curve25519` private/public key pair is generated locally on the device using WireGuard's cryptographic primitives. The private key never leaves the Android application sandbox (`Context.MODE_PRIVATE`).
2. **Automated Peer Provisioning:** The client registers only its ephemeral public key with Cloudflare WARP's public registration endpoint to obtain an encrypted WireGuard tunnel interface (`tun0`) and IPv4/IPv6 routing parameters.
3. **Zero-Persistence & Backup Isolation:**
   * `android:allowBackup="false"` is enforced in `AndroidManifest.xml` to prevent Android Auto Backup or ADB backups from extracting tunnel keys.
   * Zero third-party analytics, telemetry SDKs, crash reporters, or advertising libraries are included in the dependency tree.
4. **IPv6 Leak Prevention:** When enabled, `AllowedIPs` is configured to `0.0.0.0/0, ::/0` so all dual-stack traffic is encapsulated inside the WireGuard tunnel rather than bypassing via the carrier's native IPv6 interface.

---

## Features

- **Zero-Configuration Tunneling:** One-tap connection with automated WireGuard peer handshake and key management.
- **Multi-Region Endpoint Routing:** Switch between automatic nearest-node routing or specific regional endpoints (Switzerland, Netherlands, Germany, United Kingdom, United States, Japan).
- **Custom Anonymous DNS Resolvers:** Switch DNS inside the encrypted tunnel between **Cloudflare (`1.1.1.1`)**, **Quad9 (`9.9.9.9`)**, and **AdGuard DNS (`94.140.14.14`)**.
- **Cryptographic Identity Reset:** Purge existing WireGuard keys and provision a fresh key pair and virtual IP address in one tap.
- **Live Session Telemetry:** Real-time virtual IP verification (`api.ipify.org`), active session uptime counter, and tunnel state monitoring.

---

## Project Structure

```text
OKVPN/
├── .github/workflows/
│   └── build_apk.yml                 # Automated CI/CD APK build pipeline
├── app/
│   ├── build.gradle.kts              # Dependencies (Compose, WireGuard, OkHttp)
│   └── src/main/
│       ├── AndroidManifest.xml       # Permissions & VpnService declaration
│       ├── java/com/okvpn/app/
│       │   ├── MainActivity.kt       # Jetpack Compose UI & state management
│       │   ├── VpnManager.kt         # GoBackend & Tunnel lifecycle controller
│       │   └── AutoConfigProvider.kt # Curve25519 keygen & peer provisioning
│       └── res/
│           └── drawable/             # Vector app icon assets
├── build.gradle.kts
└── settings.gradle.kts
```

---

## Tech Stack

| Component | Technology |
| :--- | :--- |
| **Language** | Kotlin 1.9 |
| **UI Toolkit** | Jetpack Compose + Material 3 |
| **VPN Backend** | `com.wireguard.android:tunnel` (`GoBackend`) |
| **Networking** | OkHttp 4.12 + Kotlin Coroutines |
| **Min / Target SDK** | Android 7.0 (API 24) / Android 14 (API 34) |
| **CI/CD** | GitHub Actions (Temurin JDK 17 + Gradle 8.5) |

---

## Installation

### Prebuilt APK (GitHub Actions)
1. Navigate to the **Actions** tab at the top of this repository.
2. Open the latest successful workflow run.
3. Scroll down to **Artifacts** and download **`OKVPN-apk`**.
4. Extract the `.zip` archive and install **`app-debug.apk`** on your Android device (enable *Install from unknown sources* if prompted).

### Building from Source
Requirements: **JDK 17** and **Android SDK (API 34)**.

```bash
git clone https://github.com
cd OKVPN
gradle assembleDebug
```

The compiled APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Disclaimer & Threat Model Notes

* **Transport Encryption Only:** OKVPN encrypts traffic between your device and the WireGuard edge node, protecting against ISP monitoring, public Wi-Fi sniffing, and basic IP tracking. It is not an onion-routing network (such as Tor) and does not provide multi-hop anonymity against global passive adversaries.
* **Open-Source Auditability:** All source code and build workflows are publicly verifiable in this repository.

---

## Author

Developed and maintained by **VLPX25**.
