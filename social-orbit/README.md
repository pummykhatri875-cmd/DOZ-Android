# DOZ — Social Orbit
Standalone development module for the future DOZ application. The legacy Android app is untouched. No secret/API tokens, customer records or accounts are included in this branch.

## Run and verify
- Browser: run `python3 -m http.server 8765 --directory web` in this directory and open `http://localhost:8765`. PWA install requires HTTPS or localhost.
- Core tests: `npm test`.
- Browser test: install Playwright, install Chromium, start the test server above, then `node tests/browser.mjs`. Optionally set CHROMIUM_PATH to an installed browser executable.
- Android: with JDK 17, Gradle 8.9, Android SDK platform 35 and Build Tools installed, run `gradle -p android :app:assembleDebug`. Offline sideload build (debug-signed) APK in `android/app/build/outputs/apk/debug/app-debug.apk`. Debug signing is for development, not a final release. Android WebView uses a private virtual HTTPS origin to load bundled local assets; no Internet permission or remote JS loading.
- The separate Android application ID is `in.doz.socialorbit`; the final DOZ app must use its own stable package identifier, signing and data-migration mechanism.

## Local features
Workspace setup, clients and projects, multi-platform content drafting for Facebook, Instagram, LinkedIn, X, Pinterest and YouTube; search/status filters, bulk CSV/XLSX import and CSV template, local planning calendar, image and video uploads, campaign and task CRUD, profile links, manual performance data entry, reports CSV/XLSX export, print-to-PDF/share, WhatsApp approval request text and manually recorded decisions, approval gate, local calendar scheduling and external publication recording, dark mode, activity log, backup and restore. No demo client records by default.

The approved DOZ purple/blue theme and approved dedicated Social Orbit icon are used. The local workspace is **not** cloud authentication. Data lives in IndexedDB, clear site or app data and it is lost; export backups. Backups may contain client details and media — keep them private. Android clipboard/WhatsApp share only on explicit action. Manual social metrics are not platform-verified and cross-platform reach is not deduplicated. WhatsApp media needs manual attachment. Bulk import supports CSV and the first sheet of XLSX with text-formatted date/time values. Print-to-PDF uses the system print dialog.

## Integration boundaries
The data model uses a stable workspace ID, client ID, project ID, explicit post/platform/campaign/media IDs. The browser persistence adapter stores a versioned module snapshot; the future DOZ host can replace it with shared repositories and migrate the independent module. All approval state transitions are implemented in core.js. In the server version, re-implement and validate transitions server-side; client-side approvals are not trusted authorizations. The server will need authenticated roles, tenant isolation, signed expiring client approval links, queue and retry controls, encrypted token storage and secure media storage.

## Pending production requirements
- Cloud auth (registration/login/password reset, Google sign-in), team permissions, multi-device synchronization and notifications.
- OAuth app registrations and authorized platform APIs for each network. Only connect platforms that permit the specific publishing and analytics use case; no scraping, credential collection, or security bypass.
- Server-side client review links and verified approval decisions; WhatsApp Business API templates and consent if automated messages are required.
- Real scheduled publishing workers, platform-specific media/length validation, result receipts and retries; automatically retrieved post-level platform analytics, campaign performance and background insights.
- Release signing, Android emulator/device validation and final DOZ integration. No production APK is claimed by a debug build.
