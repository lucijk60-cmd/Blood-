# Security audit report

**Project:** Blood Donor Alert Android application  
**Application ID:** `com.aistudio.blooddonor.alertbd`  
**Audited revision:** `782bdf1` plus the security fixes in the working tree  
**Audit date:** 2026-12-16

## Production readiness

The project builds and its automated Android tests pass. Firestore and Storage rules use signed-in, owner-scoped checks and a deny-by-default catch-all. The application is not yet ready for an unrestricted production security sign-off because the Gemini API key is still designed to be embedded in the APK, production Firebase deployment settings were not accessed, and authenticated users can read broad request and social-feed data.

## Architecture and security inventory

The project is an Android Kotlin application using Jetpack Compose, Firebase Authentication with Google Credential Manager, Cloud Firestore, Firebase Storage, Firebase Cloud Messaging, Firebase Cloud Functions, OkHttp, and Gemini REST calls. Emergency requests and social posts are stored in Firestore. Social images are stored under owner-scoped Firebase Storage paths. FCM tokens are stored in per-user device documents. GitHub Actions builds debug and release artifacts.

The Android client contains Firebase client configuration and a Gemini build-time configuration value. Firebase client configuration in `google-services.json` contains identifiers and client API keys intended for mobile use; it does not contain a server service-account private key. The Gemini key is different because it authorizes billable model requests and is sent directly from the APK.

## Tests and checks performed

- Static inspection of Android manifest, Kotlin source, Firebase rules, Cloud Functions, Gradle configuration, GitHub Actions, backup rules, and deployment configuration.
- `bash ./gradlew testDebugUnitTest assembleDebug lintDebug --no-daemon` after fixes: passed.
- Android unit tests: passed, including `NotificationEligibilityUnitTest`.
- `git diff --check`: passed before the security changes were applied.
- Secret-pattern scan of tracked text: no private key, PEM, service-account credential, or server FCM credential found. The scan did find the Firebase client API key in `google-services.json`, which is normal public client configuration.
- `npm audit --omit=dev`: could not run because `functions/` has no lockfile. No dependency CVE result is claimed.
- OWASP ZAP, Semgrep, Trivy, Gitleaks, dynamic Android testing, Frida testing, backup extraction, and live Firebase emulator rules tests were not available or were not run.
- Production Firebase Authentication settings, App Check enforcement, deployed rules, IAM, API-key restrictions, billing quotas, and GitHub secret values were not inspected.

## Findings and fixes

### HIGH — Gemini API key can be extracted from distributed APKs

**Affected files:** `.github/workflows/android-ci.yml`, `.github/workflows/android-release.yml`, `app/build.gradle.kts`, `app/src/main/java/com/example/gemini/DonorHealthChatService.kt`.

The CI workflow writes `GEMINI_API_KEY` to `.env`. The Secrets Gradle plugin exposes it through `BuildConfig.GEMINI_API_KEY`, and the app sends it in the `x-goog-api-key` header. Anyone who receives or reverse engineers the APK can recover the key and use the project quota.

**Status:** Unfixed in this pass because the correct fix requires a server-side Gemini proxy and a deployed secret. The client must call an authenticated Cloud Function or backend endpoint. The Gemini key must be stored in a server secret manager and removed from `BuildConfig` and the APK. Until that migration is complete, live Gemini should be treated as a high-risk preview feature.

### HIGH — Release workflow could publish artifacts with a known debug-style signing key

**Affected file:** `.github/workflows/android-release.yml`.

The old workflow generated or reused a predictable fallback key when release secrets were absent. This could allow an attacker with the key to sign a malicious update for artifacts using that certificate.

**Fix applied:** The release workflow now fails unless `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD` are present. It no longer generates or reuses a debug-style key for release artifacts.

**Remaining manual action:** Configure the real production keystore secrets before creating a release. Do not use the checked-in debug keystore for production distribution. The debug keystore remains only for development compatibility and must not be used to publish updates.

### MEDIUM — Authenticated users can enumerate emergency-request PII

**Affected files:** `firestore.rules`, `BloodAlertRepository.kt`.

The request collection is readable by every signed-in user. Request documents contain patient names, phone/WhatsApp numbers, reasons, and precise coordinates. This may be intentional for the donor-matching product, but it is broad access to health and contact data.

**Status:** Unfixed because narrowing reads without changing the product architecture would break donor matching and the request feed. A safer design is to expose only minimum matching fields to donors, hide phone and exact coordinates until a user takes an authorized action, and use a server-side matching endpoint or per-user alert documents.

### MEDIUM — Authenticated users can read broad social-feed content and author metadata

**Affected files:** `firestore.rules`, `BloodAlertRepository.kt`.

Every signed-in user can list social posts, including author email, location fields when present, and arbitrary image URLs. The rule is not an ownership bypass because the feed is intentionally community-readable, but it exposes more metadata than the core photo-feed feature requires.

**Status:** Unfixed. The safe product change is to remove author email and precise location from public post documents, keep only display name and image/caption, and use owner-only reads for private metadata.

### MEDIUM — Storage MIME validation trusts client metadata

**Affected files:** `storage.rules`, `BloodAlertRepository.kt`.

Storage rules validate the client-supplied `contentType`. A malicious client can label arbitrary bytes as an image. The size and owner-path limits are useful controls, but MIME metadata alone is not content validation.

**Status:** Partially mitigated. The rules now restrict uploads to JPEG/JPG/PNG/WEBP, require a non-empty object, enforce a 10 MB limit, and deny all other paths. Full validation requires server-side content inspection or an image-processing pipeline that decodes and re-encodes the file before publication.

### MEDIUM — Sensitive local state was eligible for Android backup/transfer

**Affected files:** `app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`.

Location coordinates, FCM token state, donor cache, and request suppression IDs were stored in ordinary SharedPreferences while backup rules left default behavior in place.

**Fix applied:** The three sensitive preference files are excluded from cloud backup and device transfer on Android 12+ and older full-backup configurations.

### LOW/MEDIUM — Boot receiver accepted an unrestricted QUICKBOOT broadcast

**Affected files:** `AndroidManifest.xml`, `BootReceiver.kt`.

`BOOT_COMPLETED` and `MY_PACKAGE_REPLACED` are protected system broadcasts. The additional `android.intent.action.QUICKBOOT_POWERON` action was not protected in the manifest and could be triggered by another application on some devices, causing repeated service-start attempts.

**Fix applied:** The QUICKBOOT action was removed from both the manifest and receiver logic. The receiver now handles only the system boot and package-replaced actions.

### INFORMATIONAL — App Check is present as a dependency but enforcement was not verified

The project includes Firebase App Check dependencies, but no live project enforcement setting was inspected. App Check should be enabled and monitored in the Firebase console after verifying all production variants and SHA fingerprints.

### INFORMATIONAL — CI actions are not pinned to commit SHAs

Workflows use version tags such as `actions/checkout@v4` and `actions/setup-java@v4`. Tags are normal and maintained, but commit-SHA pinning provides stronger supply-chain reproducibility. This was not changed automatically because it requires selecting and maintaining verified action SHAs.

## Previously fixed application issues retained in this revision

The current revision also contains earlier verified fixes for notification eligibility, donor blood compatibility, missing-coordinate handling, UID-scoped FCM/location/alert state, Google login Activity-context safety, exported emergency activity protection, immutable Firestore ownership fields, social upload error recovery, lock-screen notification privacy, and executable Gradle wrapper permissions.

## Manual configuration required

1. Move Gemini requests behind an authenticated server-side proxy. Store `GEMINI_API_KEY` only in the server secret manager. Remove it from `.env` injection, `BuildConfig`, and the Android APK.
2. Configure the real release keystore secrets in GitHub Actions. Confirm that the production package is signed with the intended certificate before publishing.
3. Deploy and verify Firestore and Storage rules in the intended Firebase project. Check that the Storage rules in `firebase.json` are deployed.
4. Enable Firebase App Check enforcement after testing Google sign-in, Firestore, Storage, and FCM with the production app variants.
5. Decide the privacy model for emergency requests and social posts. If broad authenticated reads are not required, reduce fields and use narrower server-side access.
6. Add a `functions/package-lock.json` and run a reviewed dependency audit before production deployment.

## Summary

| Metric | Result |
|---|---:|
| Confirmed findings in this audit | 7 |
| Fixed in code/config during this pass | 3 |
| Partially mitigated | 1 |
| Unfixed and requiring architecture/product or infrastructure work | 3 |
| Informational findings | 2 |
| Automated Android test/build/lint runs passed | Yes |
| Dependency CVE scan completed | No; `npm audit` requires a lockfile |
| Dynamic penetration test completed | No |
| Production security sign-off | Not granted |

The application is materially safer after the verified fixes, but it should not be described as 100% secure or production-cleared until the Gemini key is removed from the APK, release signing secrets are configured, and the live Firebase privacy/App Check configuration is verified.
