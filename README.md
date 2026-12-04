# CampusConnect

**CampusConnect** is a native Android application (Kotlin, Jetpack Compose, Material 3, Hilt, Room, DataStore, WorkManager) that automates captive portal authentication across multiple campus Wi-Fi SSIDs sharing a single portal configuration.

## Core Architecture

```
One College Profile ──▶ Multiple Wi-Fi SSIDs ──▶ One Shared Captive Portal ──▶ Multiple Student Accounts
```

- **UI Layer**: Jetpack Compose + Material 3 (dark-mode-first with light/system support), 5-tab navigation (`Home`, `Networks`, `Accounts`, `Activity`, `Settings`).
- **Domain Layer**: `SsidMatcher`, `AccountSelectionEngine` (`DEFAULT`, `SMART_FALLBACK`, `MANUAL`), `RetryPolicyEvaluator`, `ExportDiagnosticsUseCase`.
- **Network & Auth Engine**: `AndroidCaptivePortalDetector` (`ConnectivityManager` + `WifiSsidResolver`), `HttpConnectivityVerifier` (`Network.openConnection` 204 probe), `DefaultPortalDiscoveryService`, `PortalUrlValidator`, `WebViewPortalAuthStrategy`, `HttpFormPostAuthStrategy`, `AuthenticationManager` state machine, and `SessionMonitor`.
- **Security**: Android Keystore AES-256-GCM encryption (`KeystoreCryptoManager`) with sanitized activity logging (`LogSanitizer`).

## Setup & Configuration

1. Open the **Networks** tab and create a **College Profile** (e.g., your university name).
2. Add your campus Wi-Fi **SSIDs** manually or tap **Add SSID** when connected.
3. Configure the **Shared Captive Portal** once (Portal URL, auth mode `WEBVIEW_AUTO` or `HTTP_POST`, field identifiers, optional redirect hosts).
4. Open the **Accounts** tab and add one or more student accounts (stored encrypted via Android Keystore).
5. Grant **Location** permission (and optionally **Notifications**) on the Home dashboard so Android exposes the connected Wi-Fi SSID.

## Building the APK & Running Tests

Requirements: JDK 17, Android SDK Platform 34 & Build-Tools 34.0.0 (`local.properties` pointing to your SDK).

```bash
# Run unit & integration tests
./gradlew testDebugUnitTest

# Run Android Lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Install on connected device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Testing with the Local Mock Captive Portal

No real campus Wi-Fi is required to test CampusConnect:

```bash
# 1. Start the standalone mock portal server
python3 tools/mock-portal/mock_portal_server.py --port 8080 --username student1 --password campuspass

# 2. Forward device/emulator port 8080 to host
adb reverse tcp:8080 tcp:8080
```

In CampusConnect:
- Set **Portal URL** to `http://127.0.0.1:8080/login` (enable *Allow HTTP portal*).
- Set **Connectivity Probe URL** in Settings to `http://127.0.0.1:8080/generate_204`.

See [PERMISSIONS_AND_SECURITY.md](docs/PERMISSIONS_AND_SECURITY.md) and [PLATFORM_LIMITATIONS.md](docs/PLATFORM_LIMITATIONS.md) for details.
