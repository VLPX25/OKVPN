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
- ** AND OTHER FEATURES!!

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

Developed and maintained by **VLPX25**.


