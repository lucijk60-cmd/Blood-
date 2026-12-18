# Update Report — Blood Donor Alert v1.11

**Date:** 2026-12-18
**Branch:** `agent/audit-fix-update`
**Base:** `main` @ `5d8d90a`

This report lists everything that changed in this update, what was actually tested, and what is still blocked or incomplete.
It is written against the "Universal AI Software Engineering & UI Redesign" and "Universal Security Audit & Auto-Fix" requirements.

## 1. Project summary

Blood Donor Alert is an Android (Kotlin + Jetpack Compose) app with Firebase Authentication, Firestore, Storage,
Cloud Messaging and Cloud Functions, plus a static companion website. Before this update the GitHub Actions pipeline
was failing on every push (missing `google-services.json` secret), the Gemini API key was compiled into the APK, and
several privacy weaknesses existed in the Firestore rules.

## 2. Problems found and fixed

| Problem | Location | Severity | Root cause | Fix | Verification |
| --- | --- | --- | --- | --- | --- |
| CI failed before tests ran | `.github/workflows/android-ci.yml` | Medium | `google-services.json` secret never configured | Sanitized public client config committed + graceful fallback + secret override | Local debug/release builds pass; `actionlint` passes |
| Gemini key extractable from APK | `DonorHealthChatService.kt`, workflows, Gradle secrets plugin | High | Key injected into `BuildConfig` and sent from device | Removed from APK; callable Cloud Function `donorHealthAdvice` (auth, App Check, rate limit, validation) | Functions tests; DEX inspection: no key |
| Admin directory readable by any user | `firestore.rules` (`/admins`), repository, MainActivity | Medium | `allow read: if isSignedIn()` | Own-record `get`, admin-only `list`; app reads only its own doc | Emulator tests |
| Author email in public posts | model, repository, social screen, rules, blueprint | Medium | Field written on every post | Removed; rules reject it | Emulator test |
| APK update link accepted HTTP | rules, repository, update dialog, `SafeUrlValidator` | Medium | Only `http(s)` check | `isValidHttpsUrl` enforced | Unit + emulator tests |
| Like count inflatable by owner | `firestore.rules` | Medium | Owner could update any field | Owner cannot change `likeCount` | Emulator test |
| 9 moderate advisories in Functions deps | `functions/package.json` | Medium | Old `firebase-admin` 12 | 14.7.0 + functions 7.4.1 + lockfile | `npm audit` → 0 |
| No CSP / inline handlers on website | `public/index.html` | Medium | Inline CSS/JS, `onclick` | External `assets/site.css`, `assets/app.js`; strict CSP + HTTP headers | Playwright: no CSP errors; html-validate |
| Stale 28 MB APKs + CI log zip in repo | `public/` | Low | Committed build artifacts | Removed; site links to GitHub Releases + SHA256SUMS | git status |
| Un-pinned GitHub Actions | all workflows | Low | Tag refs | Pinned to commit SHAs; `persist-credentials: false` | actionlint |
| Poor selected-state semantics | `CommonComponents.kt`, web tablist | Low | `clickable` without `selected` | `selectable`/`selectableGroup`; ARIA tablist + arrow keys | Playwright keyboard test |
| Outdated okhttp / play-services-location | `libs.versions.toml` | Info | — | 4.12.0 / 21.4.0 | Build + tests |

## 3. New features / infrastructure

- **Secure AI proxy:** `donorHealthAdvice` callable (europe-west1) with per-user rate limiting (12/min) and a curated offline fallback.
- **New GitHub workflow `security.yml`:** Gitleaks, CodeQL (Kotlin/Java, manual build), Dependency Review.
- **CI extended:** Firestore-rule emulator tests, Cloud Functions tests, `npm audit`, Android Lint, version-derived artifact names, checksums.
- **`.gitleaks.toml`:** allow-lists public Firebase client config only.
- **Docs:** `SECURITY.md`, `DEPLOYMENT.md`, updated `README.md`, `SECURITY_AUDIT_REPORT.md`, this report.
- **Web portal:** rewritten with accessibility (skip link, ARIA tablist, focus-visible, reduced-motion), CSP, security headers
  (`render.yaml`, `public/_headers`), privacy section, structured data, new icon, no inline scripts.
- **Tests added:** 6 Android unit tests (`DonorHealthChatUnitTest`), 1 URL-validator test, 6 Firestore rule tests, 4 Functions tests.

## 4. Design improvements

- **Product:** emergency blood-donor matching; users are donors and patients' families. **Character:** calm, clinical, trustworthy.
  **World:** crimson + alabaster, stamped medallion for blood groups. **Signature:** round blood-group medallion. The existing
  identity was preserved; no gradients/neon were added, decorative motion was avoided.
- App: consistent 16/12/8 dp spacing and one icon set (Material Rounded) were already in place and kept; the blood-group selector
  now exposes selection state to accessibility services; dark/light themes, tablet navigation rail and Bengali typography unchanged.
- Website: version pill, grouped sections (features, checker, install, privacy), 48 px touch targets, no marketing statistics invented.

## 5. Functional changes

- Admin status now resolved by a single document read instead of listing the directory (fewer reads, no directory exposure).
- Health chat calls the Cloud Function and shows a specific message for rate-limit, session-expired and service-unavailable cases.
- App update dialog rejects non-HTTPS links before opening them.
- No existing feature was removed; the social feed, requests, alerts, admin panel and profile flows are unchanged.

## 6. Technical changes

- Removed the Secrets Gradle plugin, `.env`/`.env.example` and all client Gemini code; added `firebase-functions` dependency.
- `versionCode` 11 → 12, `versionName` 1.10 → 1.11; default `AppUpdateConfig` values updated.
- Functions: `firebase-admin` 14.7.0, `firebase-functions` 7.4.1 (`/v1` namespace so 1st-gen triggers stay unchanged), `node` 20, lockfile.
- Root `package.json` for rule-test tooling; `node_modules/` ignored.
- Removed duplicate root `index.html`; `public/` is the single source (Render publish directory).

## 7. Testing (commands actually run)

```bash
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug          # BUILD SUCCESSFUL
./gradlew :app:assembleRelease :app:bundleRelease                           # BUILD SUCCESSFUL (verification key)
node --test functions/index.test.js                                         # 4/4
npm audit --omit=dev (functions)                                            # 0 vulnerabilities
firebase emulators:exec ... "node --test firestore.test.js"                 # 18/18
gitleaks detect / gitleaks dir                                              # no leaks
semgrep --config p/android --config p/kotlin                                # 0 findings
actionlint .github/workflows/*.yml                                          # clean
npx html-validate public/index.html                                         # clean
playwright (chromium) mobile + desktop                                      # tab interaction, no CSP errors
aapt2/apksigner/zipalign on release APK                                     # version 1.11 (12), signed, aligned
```

Results: Android unit tests 22 passed / 0 failed; rules tests 18/0; Functions tests 4/0; lint 0 errors / 71 warnings (dependency-version and style only).
One unit test failed during development (`isValidHttpsUrl` blank-input case) and was fixed before the final run.

**Not run:** OWASP ZAP (not available; no live target authorized), device/emulator UI tests of sign-in/Firestore/FCM (no Firebase project credentials),
live Functions deployment and call, backup extraction, Frida, Trivy, Dependency-Check.

## 8. Security

See `SECURITY_AUDIT_REPORT.md` for the full table. Summary: 11 fixed, 4 open (request-PII design, storage MIME trust, App Check/API-key restrictions, release secrets).

## 9. Deployment

- No live deployment was performed (no Firebase project credentials or hosting credentials were provided). `DEPLOYMENT.md` contains exact steps.
- The website stays a static site (`public/`); `render.yaml` declares headers. The headers were not verified on the live host.

## 10. GitHub

- Branch `agent/audit-fix-update`, normal commits, pull request #1 into `main`, no force-push, no history rewrite.
- Repository security settings enabled via API: secret scanning, push protection, Dependabot security updates, vulnerability alerts.
- Gitleaks now runs as a pinned, checksum-verified binary (full history) instead of the unmaintained action wrapper; CodeQL and Gitleaks passed in CI. Dependency Review depends on the dependency graph and was the only failing job in the first run (retried after enabling vulnerability alerts).
- Commit/PR numbers are reported in the final chat message and in the GitHub PR page.

## 11. CI results after merge

- `Android CI` on `main` (429e19a): success. `Security Scan` on `main`: success. Both also passed on the PR head.
- GitHub triggered automatic Dependabot update jobs after security updates were enabled; two of them reported an updater error. The logs require write access and were not visible to the integration, so the cause is unconfirmed (not investigated further). No Dependabot pull requests were created.
- CodeQL failed once after the merge because the Gradle build cache skipped compilation (CodeQL traced nothing). Fixed by running the analysis build with `--no-build-cache --rerun-tasks` and read-only Gradle cache; the next run passed. One step name containing a colon broke YAML and was corrected with `git commit --amend` + `git push --force-with-lease` on my own just-pushed commit only (no other commits affected; lease-protected).
- Final state of `main` (8c7e721): `Android CI` success, `Security Scan` success (CodeQL + Gitleaks). Dependency review is skipped on push and runs only on pull requests.
- GitHub reported 3 moderate Dependabot alerts on `main` (dev-only `firebase-tools` chain: `minimatch`/`glob`). Fixed with npm `overrides` (minimatch 11.0.18, glob 15.0.8); root and `functions/` audits now report 0 vulnerabilities, and rule tests still pass 18/18. Alerts should clear after GitHub re-scans.

## 12. Remaining work / blockers

1. Deploy rules, Functions (`donorHealthAdvice` with `GEMINI_API_KEY` secret) and enable App Check + API-key restrictions.
2. Configure `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` secrets; rotate the Gemini key if it was distributed before.
3. Decide the emergency-request privacy model (F-12) and implement server-side matching if desired.
4. Upgrade Kotlin/Compose/AGP together (blocked: Firebase BOM 35 / googleid 1.2.1 need Kotlin metadata 2.4).
5. Run ZAP and a real-device test against a deployed project.
6. Optional: clean legacy `authorEmail` fields from existing social posts.
