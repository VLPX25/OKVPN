# OKVPN

**OKVPN** is an open-source, zero-configuration WireGuard VPN client for Android engineered for instant IP masking, minimal overhead, and transparent client-side cryptography.

Built natively in Kotlin with Jetpack Compose and the official `wireguard-android` Go backend, OKVPN eliminates the need for accounts, subscriptions, or manual `.conf` imports while enforcing a strict client-side zero-logs architecture.

---

## Download

👉 **[Download Latest OKVPN.apk](../../releases/latest)**

1. Open the link above (or navigate to the **Releases** section of this repository).
2. Under **Assets**, tap **`OKVPN.apk`** to download the installer.
3. Open the downloaded file on your Android device and tap **Install** (*enable "Install from unknown sources" if prompted*).

---

## How It Works (Architecture & Security Model)

OKVPN operates without a centralized user database, backend server, or proprietary control plane:

1. **Client-Side Key Generation:** Upon initial connection or manual identity reset, a `Curve25519` private/public key pair is generated locally on the device using WireGuard's cryptographic primitives. The private key never leaves the Android application sandbox (`Context.MODE_PRIVATE`).
2. **Automated Edge Provisioning:** The client registers only its ephemeral public key with Cloudflare WARP's public registration API to provision an encrypted WireGuard tunnel (`tun0`) and assign a masked public IP (`104.28.x.x`).
3. **Anycast Routing & Endpoint Selection:** Traffic is routed through Cloudflare's global Anycast network to the nearest low-latency edge data center. Users can switch between multiple edge endpoints (`162.159.192.x` / `162.159.193.x` / `162.159.195.x`) to bypass restrictive network filters or congested routes.
4. **Zero-Persistence & Backup Isolation:**
   * `android:allowBackup="false"` is enforced in `AndroidManifest.xml` to prevent Android Auto Backup or ADB backups from extracting tunnel keys.
   * Zero third-party analytics, telemetry SDKs, crash reporters, or advertising libraries are included.
5. **IPv6 Leak Prevention:** When enabled, `AllowedIPs` is set to `0.0.0.0/0, ::/0` so all dual-stack traffic is encapsulated inside the WireGuard tunnel rather than leaking via the carrier's native IPv6 interface.

---

## Features

- **One-Tap Zero-Config Connection:** Instant WireGuard tunnel setup with no accounts or configuration files required.
- **Multiple Cloudflare Edge Endpoints:** Switch between automatic nearest-edge routing or alternative Cloudflare Anycast endpoints for stability and firewall traversal.
- **Custom Anonymous DNS Resolvers:** Switch DNS inside the encrypted tunnel between **Cloudflare (`1.1.1.1`)**, **Quad9 (`9.9.9.9`)**, and **AdGuard DNS (`94.140.14.14`)**.
- **Cryptographic Identity Reset:** Purge stored WireGuard keys and generate a fresh `Curve25519` key pair and virtual IP in one tap.
- **Live Session Telemetry:** Real-time virtual IP verification, active session uptime counter, and tunnel state monitoring.

---

## Project Structure

```text
OKVPN/
├── .github/workflows/
│   └── build_apk.yml                 # Automated CI/CD APK build & release pipeline
├── app/
│   ├── build.gradle.kts              # Dependencies (Compose, WireGuard, OkHttp)
│   └── src/main/
│       ├── AndroidManifest.xml       # Permissions & VpnService declaration
│       ├── java/com/okvpn/app/
│       │   ├── MainActivity.kt       # Jetpack Compose UI & state management
│       │   ├── VpnManager.kt         # GoBackend & Tunnel lifecycle controller
│       │   └── AutoConfigProvider.kt # Curve25519 keygen & edge provisioning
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

## Building from Source

Requirements: **JDK 17** and **Android SDK (API 34)**.

```bash
gh repo clone VLPX25/OKVPN
cd OKVPN
gradle assembleDebug
```

The compiled APK will be generated at:
`app/build/outputs/apk/debug/app-debug.apk`

---

## Disclaimer & Threat Model Notes

* **Anycast IP Masking (No Geo-Spoofing):** Because OKVPN routes traffic over Cloudflare's Anycast network, your real IP address is hidden and your traffic is encrypted, but your exit IP remains geolocated in your nearest regional data center rather than spoofing foreign countries.
* **Transport Encryption:** OKVPN protects against ISP tracking, public Wi-Fi sniffing, and direct IP exposure. It is not a multi-hop onion-routing network like Tor.

---

## Author

Developed and maintained by **VLPX25**.

