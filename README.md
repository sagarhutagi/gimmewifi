# gimmewifi

**gimmewifi** is a minimal, universal **Android, Windows, and Linux** app that automatically signs you into PES University Wi-Fi captive portals (`rr.pes.edu:8090`) across campus and hostel networks.

## Features

- **Automatic Sign-In**: Detects when your Wi-Fi requires captive portal login and signs in automatically (no Location permission required on Android).
- **One-Tap Connect / Disconnect**: Minimal black-and-green Home screen with a single circular pulsing **CONNECT** / **DISCONNECT** button.
- **Multiple Accounts**: Save multiple accounts in the **Accounts** tab. If one account fails or hits a login limit, **gimmewifi** automatically tries the next enabled account.
- **Encrypted Storage**: Passwords are encrypted locally using AES-256-GCM (Android Keystore on mobile; local `0600` key on desktop) and never leave your device except to sign into the campus portal.
- **Activity Log**: Keeps the latest 100 connection and sign-in events.
- **Auto-Start on Boot**: Resumes monitoring automatically after a restart on Android, Windows, and Linux (XDG autostart).
- **Optional Biometric Lock (Android)**: Enable fingerprint, face, or PIN lock from **Settings** (off by default).

## Download

Get the build for your device from [Releases](https://github.com/sagarhutagi/gimmewifi/releases):

| Platform | Architecture / Distro | File |
|---|---|---|
| **Android** | Any Android 10+ (ARM64, ARMv7, x86, x86_64) | `app-debug.apk` |
| **Windows** | 64-bit Intel / AMD (x64) | `gimmewifi-windows-amd64.exe` |
| **Windows** | ARM64 (Snapdragon / Surface) | `gimmewifi-windows-arm64.exe` |
| **Windows** | 32-bit (x86) | `gimmewifi-windows-386.exe` |
| **Linux** | Arch, Fedora, Ubuntu, Debian (x86_64) | `gimmewifi-linux-amd64` |
| **Linux** | Arch, Fedora, Ubuntu, Raspberry Pi (ARM64) | `gimmewifi-linux-arm64` |

> All Linux binaries are compiled statically (`CGO_ENABLED=0`) with zero external library or `glibc` dependencies, so they run identically across Arch, Fedora, Ubuntu, Debian, and other distributions.

## Quick Start

- **Android**: Install the APK, open **Accounts** → **Add**, and enter your Wi-Fi credentials.
- **Windows**: Double-click the `.exe` for your CPU, open **Accounts** → **Add**, and enter your credentials.
- **Linux**:
  ```bash
  chmod +x gimmewifi-linux-amd64
  ./gimmewifi-linux-amd64
  ```

> **Android Note (MIUI / HyperOS / ColorOS)**: If background auto-connect is restricted by your phone's battery saver, set **gimmewifi** battery optimization to **No restrictions** in Android App Info.

## Building from Source

- **Android**: `./gradlew assembleDebug`
- **Desktop (all platforms)**:
  ```bash
  cd desktop
  CGO_ENABLED=0 GOOS=linux GOARCH=amd64 go build -trimpath -ldflags="-s -w" -o dist/gimmewifi-linux-amd64 .
  CGO_ENABLED=0 GOOS=linux GOARCH=arm64 go build -trimpath -ldflags="-s -w" -o dist/gimmewifi-linux-arm64 .
  CGO_ENABLED=0 GOOS=windows GOARCH=amd64 go build -trimpath -ldflags="-s -w -H windowsgui" -o dist/gimmewifi-windows-amd64.exe .
  CGO_ENABLED=0 GOOS=windows GOARCH=arm64 go build -trimpath -ldflags="-s -w -H windowsgui" -o dist/gimmewifi-windows-arm64.exe .
  CGO_ENABLED=0 GOOS=windows GOARCH=386 go build -trimpath -ldflags="-s -w -H windowsgui" -o dist/gimmewifi-windows-386.exe .
  ```

## Creator

- GitHub: [github.com/sagarhutagi](https://github.com/sagarhutagi)
- LinkedIn: [linkedin.com/in/sagarhutagi](https://www.linkedin.com/in/sagarhutagi/)
