# gimmewifi

**gimmewifi** is a minimal **Android, Windows, and Linux** app that automatically signs you into PES University Wi-Fi captive portals (`rr.pes.edu:8090`) across campus and hostel networks.

## Features

- **Automatic Sign-In**: Detects when your Wi-Fi requires captive portal login and signs in automatically (no Location permission required on Android).
- **One-Tap Connect / Disconnect**: Minimal black-and-green Home screen with a single circular pulsing **CONNECT** / **DISCONNECT** button.
- **Multiple Accounts**: Save multiple accounts in the **Accounts** tab. If one account fails or hits a login limit, **gimmewifi** automatically tries the next enabled account.
- **Encrypted Storage**: Passwords are encrypted locally using AES-256-GCM (Android Keystore on mobile; local `0600` key on desktop) and never leave your device except to sign into the campus portal.
- **Activity Log**: Keeps the latest 100 connection and sign-in events.
- **Auto-Start on Boot**: Resumes monitoring automatically after a restart on Android, Windows, and Linux.
- **Optional Biometric Lock (Android)**: Enable fingerprint, face, or PIN lock from **Settings** (off by default).

## Download & Setup

Download from the [Releases](https://github.com/sagarhutagi/gimmewifi/releases) page:

- **Android**: `gimmewifi-v1.0.0.apk` (Android 10+)
- **Windows**: `gimmewifi-windows-amd64.exe` (double-click to launch; auto-starts silently on login)
- **Linux**: `gimmewifi-linux-amd64` (`chmod +x gimmewifi-linux-amd64 && ./gimmewifi-linux-amd64`)

1. Open **gimmewifi**.
2. Go to **Accounts**, tap **Add**, and enter your Wi-Fi username and password.
3. Connect to campus Wi-Fi — **gimmewifi** signs in automatically, or tap **CONNECT** / **DISCONNECT** anytime on **Home**.

> **Android Note (MIUI / HyperOS / ColorOS)**: If background auto-connect is restricted by your phone's battery saver, set **gimmewifi** battery optimization to **No restrictions** in Android App Info.

## Building from Source

- **Android**: `./gradlew assembleDebug`
- **Windows & Linux**:
  ```bash
  cd desktop
  GOOS=linux GOARCH=amd64 go build -trimpath -ldflags="-s -w" -o dist/gimmewifi-linux-amd64 .
  GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o dist/gimmewifi-windows-amd64.exe .
  ```

## Creator

- GitHub: [github.com/sagarhutagi](https://github.com/sagarhutagi)
- LinkedIn: [linkedin.com/in/sagarhutagi](https://www.linkedin.com/in/sagarhutagi/)
