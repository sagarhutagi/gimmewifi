# Android Platform Limitations & Fallbacks

CampusConnect is designed around official Android 10–14 (`API 29–34`) networking and background execution rules:

1. **Wi-Fi Selection & Force-Connect**:
   - Android does not allow third-party apps to silently force-connect to arbitrary saved Wi-Fi networks or override user Wi-Fi preferences.
   - Android manages Wi-Fi association; CampusConnect detects when Android connects to a registered campus SSID and handles captive portal authentication.

2. **Wi-Fi SSID Redaction**:
   - On Android 10+, `WifiInfo.ssid` returns `<unknown ssid>` unless `ACCESS_FINE_LOCATION` is granted **and** device Location Services are turned ON.
   - When redacted, CampusConnect surfaces a clear guidance banner on the Dashboard with direct permission/settings actions.

3. **Background Execution & Android 12+ Foreground Service Restrictions**:
   - Android 12+ restricts launching foreground services from background `BroadcastReceiver` wakeups.
   - **Recommended reliable mode**: Enable **Persistent Background Monitor** in Settings (`WifiMonitorService`) for immediate real-time portal detection and auto-login.
   - **Battery-saving fallback**: With persistent monitoring off, `ConnectivityManager` PendingIntent + `WorkManager` (`CaptivePortalSyncWorker`) schedules an expedited check and posts an actionable sign-in notification when manual/foreground execution is required.

4. **Cellular Data Hijacking on Captive Portals**:
   - While a Wi-Fi network is unvalidated (`NET_CAPABILITY_CAPTIVE_PORTAL`), Android routes default app traffic over Cellular Data.
   - CampusConnect explicitly probes via `Network.openConnection(url)` and temporarily binds the process to the Wi-Fi `Network` during WebView authentication, unbinding immediately afterward.

5. **Non-Standard / CAPTCHA / MFA Portals**:
   - If a portal uses CAPTCHA, 2FA, or an unrecognized DOM structure, `WebViewPortalAuthStrategy` detects `UnsupportedPortal` and provides a one-tap **Manual Portal** WebView bound to the campus Wi-Fi network.
