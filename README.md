# gimmewifi

**gimmewifi** is a minimal Android app that automatically signs you into PES University Wi-Fi captive portals (`rr.pes.edu:8090`) across campus and hostel networks.

## Features

- **Automatic Sign-In**: Detects when your Wi-Fi requires captive portal login and signs in automatically without needing Location permission.
- **One-Tap Connect / Disconnect**: Minimal black-and-green Home screen with a single circular **CONNECT** / **DISCONNECT** button.
- **Multiple Accounts**: Save multiple accounts in the **Accounts** tab. If one account fails or hits a login limit, **gimmewifi** automatically tries the next enabled account.
- **Encrypted Storage**: Passwords are encrypted locally using Android Keystore (AES-256-GCM) and never leave your device except to sign into the campus portal.
- **Activity Log**: Keeps the latest 100 connection and sign-in events.
- **Optional Biometric Lock**: Enable fingerprint, face, or PIN lock from **Settings** (off by default).
- **Restart Ready**: Automatically resumes network monitoring after a device reboot.

## Download & Setup

1. Download the latest APK (`gimmewifi-v1.0.0.apk`) from the [Releases](https://github.com/sagarhutagi/gimmewifi/releases) page and install it (Android 10+).
2. Open **gimmewifi** and allow notifications if prompted.
3. Go to the **Accounts** tab, tap **Add**, and enter your Wi-Fi username and password.
4. Connect to campus Wi-Fi — **gimmewifi** handles the login automatically, or you can tap **CONNECT** / **DISCONNECT** anytime on **Home**.

> **Note (MIUI / HyperOS / ColorOS)**: If background auto-connect is restricted by your phone's battery saver, set **gimmewifi** battery optimization to **No restrictions** in Android App Info.

## Building from Source

```bash
./gradlew assembleDebug
```

## Creator

- GitHub: [github.com/sagarhutagi](https://github.com/sagarhutagi)
- LinkedIn: [linkedin.com/in/sagarhutagi](https://www.linkedin.com/in/sagarhutagi/)
