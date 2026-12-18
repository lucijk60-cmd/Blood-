# Security Audit Report — Blood Donor Alert

**Repository:** `lucijk60-cmd/Blood-`
**Application ID:** `com.aistudio.blooddonor.alertbd` (v1.11, versionCode 12)
**Audited revision:** `main` @ `5d8d90a` + changes on branch `agent/audit-fix-update`
**Audit date:** 2026-12-18
**Framework:** OWASP Top 10 / OWASP ASVS / OWASP ZAP-inspired checks

> This report distinguishes **manually verified** findings from **automated tool output**.
> It does not claim the application is 100% secure. No live Firebase project, production console,
> IAM, billing or keystore was accessed, so live configuration could not be verified.

## 1. Architecture overview

| Component | Technology |
| --- | --- |
| Android app | Kotlin 2.2, Jetpack Compose (Material 3), AGP 9.1, minSdk 24 / targetSdk 36 |
| Authentication | Firebase Authentication + Google Credential Manager (Google ID) |
| Data | Cloud Firestore (named database), Firebase Storage |
| Push | Firebase Cloud Messaging + a foreground data-sync service and boot receiver |
| Backend | Firebase Cloud Functions (Node.js 20, `firebase-functions` 7, `firebase-admin` 14) in `europe-west1` |
| AI | Gemini via the callable function `donorHealthAdvice` (server-side key) |
| Web portal | Static site in `public/` (Render), no cookies, no third-party scripts |
| CI/CD | GitHub Actions: build/test/lint, rule tests, Functions tests, release signing, Gitleaks, CodeQL, Dependency Review |

## 2. Security inventory (before this pass)

- Auth: Google sign-in only; admin status from `admins/{email}` documents; super admin fixed to one verified email.
- Firestore rules: default deny, owner checks, field validation for users/requests/social posts/config/admins.
- Storage rules: owner-scoped `social_posts/{uid}/...`, image MIME allow-list, 10 MB limit, deny-by-default.
- Backup: sensitive `SharedPreferences` excluded from cloud backup and device transfer.
- Release workflow refused debug-key signing when release secrets were absent.
- Known gaps at the start: Gemini key compiled into the APK, admin directory readable by every signed-in user,
  author email stored in public posts, `http://` allowed for APK update links, CI failing, vulnerable Functions deps,
  no CSP on the web portal, un-pinned actions, stale APK binaries in the repository.

## 3. Tests and tools performed

| # | Check | Tool | Result |
| --- | --- | --- | --- |
| 1 | Android unit tests | `./gradlew :app:testDebugUnitTest` (JUnit, Robolectric) | **22 / 22 passed** |
| 2 | Android Lint | `./gradlew :app:lintDebug` | **0 errors, 71 warnings** (style/dependency-version only; no security category) |
| 3 | Debug APK build | `./gradlew assembleDebug` | passed |
| 4 | Release APK + AAB build | `./gradlew assembleRelease bundleRelease` (verification-only key) | passed; APK zipalign OK; `debuggable` not set |
| 5 | Firestore/Storage rule tests | Firebase Emulator + `@firebase/rules-unit-testing` | **18 / 18 passed** |
| 6 | Cloud Functions unit tests | `node --test` | **4 / 4 passed** |
| 7 | Dependency audit (Functions) | `npm audit --omit=dev` | **0 vulnerabilities** (after upgrade) |
| 8 | Dependency audit (root, dev-only) | `npm audit` | 7 moderate, all in `firebase-tools` devDependency chain (`minimatch`); not shipped to users |
| 9 | Secret scan | Gitleaks 8.28 over full history and working tree | **no leaks** after allow-listing public Firebase client config |
| 10 | Static analysis | Semgrep `p/android`, `p/kotlin`; Android Lint security checks | **0 findings** (limited Kotlin rule coverage) |
| 11 | Workflow validation | `actionlint` 1.7.7 | passed |
| 12 | Web portal | `html-validate`, Node syntax check, Playwright (Chromium, 390 px and 1280 px) | no console errors after CSP fix; keyboard/ARIA tab interaction verified |
| 13 | APK content inspection | `aapt2`, `strings`, `apksigner`, `zipalign` | no Gemini key / `x-goog-api-key` / `generativelanguage.googleapis.com` in DEX |
| 14 | OWASP ZAP | not run | **Not available** in the environment; no active scanning was performed (and no production system was authorized for active scanning) |
| 15 | Dynamic Android testing / Frida / backup extraction | not run | requires a device or emulator with a live Firebase project |
| 16 | Live Firebase configuration | not inspected | no credentials for the Firebase/Google Cloud console were available |

## 4. Findings

Severity: CRITICAL / HIGH / MEDIUM / LOW / INFORMATIONAL.

| ID | Severity | Finding | Status |
| --- | --- | --- | --- |
| F-01 | HIGH | Gemini API key compiled into the APK | **Fixed** |
| F-02 | MEDIUM | Any signed-in user could list the admin directory | **Fixed** |
| F-03 | MEDIUM | Social posts stored and published author email | **Fixed (new writes)** |
| F-04 | MEDIUM | APK update link accepted plain HTTP | **Fixed** |
| F-05 | MEDIUM | Post owner could inflate `likeCount` | **Fixed** |
| F-06 | MEDIUM | CI failing because `google-services.json` secret was missing | **Fixed** |
| F-07 | MEDIUM | 9 moderate `uuid` advisories via `firebase-admin` | **Fixed** |
| F-08 | MEDIUM | Web portal had no CSP and used inline handlers | **Fixed** |
| F-09 | LOW | Stale 28 MB APK binaries and a CI log archive in `public/` | **Fixed** |
| F-10 | LOW | Actions referenced by tags instead of commit SHAs | **Fixed** |
| F-11 | LOW | Blood-group selector lacked selected-state semantics; web tablist lacked ARIA/keyboard support | **Fixed** |
| F-12 | MEDIUM | Emergency requests (name, phone, coordinates) readable by all signed-in users | **Open — accepted product design** |
| F-13 | MEDIUM | Storage MIME validation trusts client-supplied `contentType` | **Open — partially mitigated** |
| F-14 | INFO | App Check enforcement for Firestore/Storage not verified | Manual step |
| F-15 | INFO | Android API-key restrictions, release keystore secrets | Manual step |

### F-01 (HIGH) — Gemini API key embedded in the APK

- **Affected files (before):** `.github/workflows/android-ci.yml`, `.github/workflows/android-release.yml`, `app/build.gradle.kts` (Secrets plugin), `.env.example`, `app/src/main/java/com/example/gemini/DonorHealthChatService.kt`
- **Root cause:** the key was injected into `BuildConfig` at build time and sent from the device directly to `generativelanguage.googleapis.com`.
- **Impact:** anyone with the APK could extract the key and consume the project's quota/billing.
- **Fix implemented:** removed the Secrets Gradle plugin, `.env` injection and all client-side Gemini code. Added the callable Cloud Function `donorHealthAdvice` that requires Firebase Auth, requests App Check enforcement, validates and limits input (1 000-char message, 8 history items, 2 000 chars each), rate limits to 12 requests/minute per user (Firestore transaction in a client-inaccessible `rate_limits` collection), and reads the key from the Functions secret `GEMINI_API_KEY`. The Android client now calls the function through the Firebase Functions SDK and falls back to the curated offline guide on error.
- **Verification:** Functions unit tests pass; DEX inspection of the release APK shows no key, no `x-goog-api-key` and no Gemini endpoint; Android unit tests and builds pass.
- **Remaining manual action:** `firebase functions:secrets:set GEMINI_API_KEY` + `firebase deploy --only functions`. The live function was **not deployed or called** (no credentials). If the old key was ever in a public APK, **rotate it** in Google AI Studio / Google Cloud.

### F-02 (MEDIUM) — Admin directory exposed to all users

- **Affected files:** `firestore.rules` (`/admins`), `BloodAlertRepository.kt`, `MainActivity.kt`.
- **Root cause:** `allow read: if isSignedIn()` on the admins collection; the app listed the whole collection to compute `isAdmin`.
- **Fix:** `get` only for the caller's own record or an admin; `list` only for admins. The app now reads only `admins/{own-email}` (`observeIsAdmin`); the admin screen still lists the directory because it is admin-only.
- **Verification:** emulator tests "Admin directory: users can read only their own record", "Unverified users cannot list admins".

### F-03 (MEDIUM) — Author email in public social posts

- **Affected files:** `SocialPost.kt`, `BloodAlertRepository.kt`, `SocialMediaScreen.kt`, `firestore.rules`, `firebase-blueprint.json`.
- **Fix:** field removed from the model and writes; rules reject any create/update containing `authorEmail`.
- **Verification:** emulator test "Social posts must not store the author email".
- **Remaining:** posts created by older versions may still contain the field. Owners or admins can delete/re-post them; a one-off Admin SDK script could remove it (not run).

### F-04 (MEDIUM) — Plain-HTTP APK update URL

- **Affected files:** `firestore.rules`, `BloodAlertRepository.kt`, `SafeUrlValidator` (`NotificationEligibility.kt`), `InAppUpdateDialog.kt`.
- **Root cause:** `isValidHttpUrl` allowed `http://` for `app_config/update.apkDownloadUrl`; a network attacker could swap the installer.
- **Fix:** new `isValidHttpsUrl` enforced by the rules and by the client before showing/opening the update.
- **Verification:** Android unit test + emulator test "App update config rejects plain-HTTP APK download links".

### F-05 (MEDIUM) — Like-count manipulation

- **Affected files:** `firestore.rules`.
- **Fix:** owners may edit caption/image but not change `likeCount` on update (admins may).
- **Verification:** emulator test "Post owner cannot inflate likeCount but can still edit caption".

### F-06 (MEDIUM) — CI pipeline was red

- **Root cause:** the `Prepare google-services.json` step failed because `GOOGLE_SERVICES_JSON_BASE64` / `GOOGLE_SERVICES_JSON` were not configured; every run since `71d60db` failed before tests.
- **Fix:** committed a sanitized `app/google-services.json` containing only the public client identifiers of this app (removed an unrelated app entry), kept the secret override, and made the step warn-and-continue when no file exists (`googleServices.missing.passthrough` already allows the build).
- **Verification:** full local build of debug and release variants succeeded with the committed file.
- **Note:** the Firebase **client** API key is not a secret, but it **must be restricted** (Android apps + SHA-1) — see `SECURITY.md`.

### F-07 (MEDIUM) — Vulnerable transitive dependency

- **Fix:** `firebase-admin` 12 → 14.7.0, `firebase-functions` 5 → 7.4.1 (v1 compatibility namespace kept), lockfile added.
- **Verification:** `npm audit --omit=dev` → 0 vulnerabilities; unit tests pass; `require()` loads all exports.

### F-08 (MEDIUM) — Web portal CSP

- **Fix:** CSS/JS moved to `public/assets/`, inline `onclick` removed, strict CSP meta + `render.yaml`/`public/_headers` HTTP headers (CSP with `frame-ancestors 'none'`, `X-Frame-Options`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`, HSTS).
- **Verification:** Playwright shows no CSP violations; `frame-ancestors` moved to the HTTP header because browsers ignore it in `<meta>`.
- **Limitation:** headers are delivered only when hosted by Render/Netlify/Cloudflare using the provided config; the headers were not tested on the live deployment.

### F-09 (LOW) — Stale binaries in the repository

- **Fix:** removed `public/BloodAlert.apk`, `public/app-debug.apk` (≈56 MB) and `public/assets/aistudio/logs_*.zip`; the portal links to GitHub Releases (with `SHA256SUMS.txt`).
- **Note:** deleting files from history was **not** performed (it would require force-push); they remain reachable in old commits.

### F-10 (LOW) — Supply-chain pinning

- All third-party actions pinned to commit SHAs with version comments; `persist-credentials: false` on checkout.

### F-11 (LOW) — Accessibility

- `BloodGroupSelectorGrid` now uses `selectable` + `selectableGroup` (TalkBack announces the selection); web blood-group tablist supports `aria-selected`, arrow keys and focus management; skip link, focus-visible styles and reduced-motion support added.

### F-12 (MEDIUM, open) — Request PII visible to all signed-in users

- Patient name, WhatsApp number, reason and coordinates are readable by every signed-in user so donors can respond. This is the core product design. It is mitigated by Firebase Auth + (planned) App Check and by the rules' validation, but it remains a privacy risk (enumeration of patients' data).
- **Recommendation (not implemented, changes product architecture):** expose only matching fields to donors, hide the phone number until a user opts in, use a server-side matching endpoint.

### F-13 (MEDIUM, partially mitigated) — Storage content-type trust

- Rules validate the declared `contentType` and size; a malicious client can still label arbitrary bytes as an image. Full mitigation needs server-side decoding/re-encoding (e.g. a Cloud Function or App Check + post-processing).

### F-14 / F-15 (INFO) — Manual Firebase configuration

1. Restrict the Android API key (package + SHA-1 fingerprints) in Google Cloud Console.
2. Enable App Check (Play Integrity) and monitor, then enforce for Firestore and Storage.
3. Deploy `firestore.rules`, `storage.rules` and the functions to the real project.
4. Add `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` secrets for releases (the repository `debug.keystore` is a public debug key; it must never sign a published release).
5. Rotate the Gemini key if it was ever distributed in an APK.
6. Enable 2-step verification on the super-admin Google account.

## 5. Dependency upgrade assessment

| Package | Old | New | Decision |
| --- | --- | --- | --- |
| `okhttp`, `logging-interceptor` | 4.10.0 | 4.12.0 | Upgraded (same major) |
| `play-services-location` | 21.3.0 | 21.4.0 | Upgraded (patch/minor) |
| `firebase-admin` / `firebase-functions` | 12 / 5 | 14.7.0 / 7.4.1 | Upgraded (fixes advisories) |
| Compose BOM, Kotlin, AGP, Firebase Android BOM 35, googleid 1.2.1, credentials 1.6 | — | latest | **Not upgraded.** Trial build failed: Firebase BOM 35.3.0 / googleid 1.2.1 are compiled with Kotlin metadata 2.4, while the project uses Kotlin 2.2.10. Requires a coordinated Kotlin/Compose/AGP upgrade and full UI regression testing. |

## 6. Summary

| Metric | Result |
| --- | ---: |
| Total findings | 15 |
| Fixed in this pass | 11 |
| Open (design/architecture/manual) | 4 (F-12, F-13, F-14, F-15) |
| False positives | 0 |
| Automated test suites passed | 5 (unit 22, rules 18, functions 4, lint, builds) |
| Tests failed | 0 (after fixes; 1 transient unit-test failure found and fixed during the pass) |
| Production sign-off | **Not granted** |

## 7. Production readiness

The Android app, rules, Functions and web portal build and pass their automated tests; no secret is shipped in the APK. Before release: deploy and test the functions against a real project, configure App Check and API-key restrictions, deploy the rules, configure release signing secrets, decide the F-12 privacy model, and run dynamic testing (ZAP against the deployed portal, a device test of sign-in, Firestore and FCM). Until then the app should not be described as fully secure.
