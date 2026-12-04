# CampusConnect — Permissions & Security Architecture

## 1. Required Android Permissions

| Permission | Purpose | Security & Privacy Scope |
|---|---|---|
| `INTERNET` | Perform connectivity probes and load the user-configured captive portal. | Only communicates with the configured probe endpoint and user-approved portal host. Zero analytics or external telemetry. |
| `ACCESS_NETWORK_STATE` | Observe Wi-Fi network availability, `NetworkCapabilities`, and `LinkProperties` via `ConnectivityManager`. | Read-only network state inspection. |
| `ACCESS_WIFI_STATE` | Read current `WifiInfo` (SSID/BSSID) when available. | Read-only. |
| `CHANGE_NETWORK_STATE` | Bind WebView/socket traffic to the unvalidated Wi-Fi `Network` during captive portal login and report connectivity post-login. | Scoped to active captive portal authentication only; unbound immediately afterward. |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Required by Android 10–14 (`API 29–34`) to read the connected Wi-Fi SSID and BSSID from `WifiInfo`. | CampusConnect never stores GPS coordinates or tracks physical location. |
| `ACCESS_BACKGROUND_LOCATION` *(optional)* | Allows reading Wi-Fi SSID in the background when the persistent foreground service is not running. | Optional; users can decline and rely on foreground service or manual tap. |
| `POST_NOTIFICATIONS` *(API 33+)* | Notify on login status, session loss, or manual intervention prompts. | Controlled individually in Settings; never logs credentials. |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, `FOREGROUND_SERVICE_LOCATION` | Supports the opt-in `WifiMonitorService` for real-time Wi-Fi monitoring on Android 12–14. | Opt-in via Settings. |
| `RECEIVE_BOOT_COMPLETED` | Re-registers passive network monitoring and log retention cleanup after reboot. | No sensitive data accessed at boot. |

## 2. Credential & Portal Security Controls

- **Android Keystore AES-256-GCM**: Passwords are encrypted with a hardware-backed (where supported) non-exportable AES-256-GCM key (`campusconnect_credential_aes_key_v1`) using a fresh random 12-byte IV per encryption. Plaintext passwords are never written to Room, DataStore, or logs.
- **No Cloud Backup**: `android:allowBackup="false"` and `data_extraction_rules.xml` exclude databases and preferences from cloud/device transfers because Keystore keys are device-bound.
- **Strict WebView Isolation**:
  - `allowFileAccess = false`, `allowContentAccess = false`, `allowFileAccessFromFileURLs = false`, `allowUniversalAccessFromFileURLs = false`.
  - Zero `@JavascriptInterface` bridges exposed.
  - `onReceivedSslError` cancels immediately (`handler.cancel()`); TLS validation is never bypassed.
  - Scripts are injected **only** when `PortalConfiguration.isUserApproved == true` and the current URL host matches `portalUrl`, `loginUrl`, or `allowedRedirectHosts`.
- **Sanitized Logging**: `LogSanitizer` redacts password/token/cookie patterns before persisting activity logs or generating diagnostic exports.
