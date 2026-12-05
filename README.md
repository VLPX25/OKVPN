# OKVPN

**OKVPN** is an open-source, zero-configuration WireGuard VPN client for Android built with Kotlin and Jetpack Compose.

---

## Quick Download

👉 **[Download Latest OKVPN.apk](../../releases/latest)**

---

## Core Architecture & Security Model

- **Local Key Generation:** Uses `Curve25519` key pairs generated inside the Android app sandbox.
- **Cloudflare WARP Integration:** Registers ephemeral public keys to establish an encrypted WireGuard tunnel (`tun0`).
- **Stealth Ports:** Supports UDP ports **`2408`**, **`500`**, **`4500`**, and **`1701`**.
- **Zero-Persistence:** Enforces `android:allowBackup="false"` and `FLAG_SECURE` screen-capture protection without telemetry or user accounts.
- AND OTHER FEATURES!!

---

## Key Features

- **Zero-Config Connection:** One-tap setup.
- **Key Rotation:** Automatic key wipe option on disconnect.
- **Custom DNS:** Cloudflare (`1.1.1.1`), Quad9 (`9.9.9.9`), and AdGuard DNS (`94.140.14.14`).

---

## Tech Stack & Compatibility

- **Language & UI:** Kotlin, Jetpack Compose, Material 3
- **Compatibility:** Android 7.0 (API 24) to Android 14 (API 34)

---

## Building from Source

```bash
gh repo clone VLPX25/OKVPN
cd OKVPN
gradle assembleDebug
```

---

## Disclaimer
## 🔒 Privacy & Zero-Logs Policy

* **Zero App-Side Logs:** This application does not collect, store, or transmit any user data, connection timestamps, or browsing history. WireGuard configurations are generated and applied locally on your device—no intermediary servers or user accounts are involved.
* **Cloudflare WARP Infrastructure:** Traffic is routed directly through Cloudflare's network via the WireGuard protocol. While we collect zero data, connections are subject to the [Cloudflare WARP Privacy Policy](https://cloudflare.com) (Cloudflare does not log browsing activity and purges temporary technical connection metadata within 24 hours).
* **No Geo-Spoofing:** Because this app utilizes Cloudflare's Anycast network to optimize speed and encryption, it masks your ISP IP address but routes traffic through your nearest data center rather than changing your virtual country.
* 

Developed and maintained by **VLPX25**.


