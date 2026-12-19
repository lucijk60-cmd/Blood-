# Security Policy — Blood Donor Alert

## Version policy

| Version | Supported |
| ------- | --------- |
| 1.16.x  | Candidate only; debug build, not yet a production release |
| Earlier | Update to a signed release after it is published |

## Reporting a vulnerability

Please **do not** open a public issue for security problems.
Use [GitHub private vulnerability reporting](https://github.com/lucijk60-cmd/Blood-/security/advisories/new)
or contact the maintainer privately. You can expect an acknowledgement within a few days.

Please include the affected version, component (Android app, Firestore rules, Cloud Functions or web portal),
and steps to reproduce. Never include real user data or live credentials in a report.

## Security design overview

- **Authentication:** Google Sign-In through Android Credential Manager / Firebase Authentication.
  Admin privileges require a verified email; the super-admin account is fixed in `firestore.rules`.
- **Authorization:** all Firestore and Cloud Storage access is checked server-side by security rules
  (`firestore.rules`, `storage.rules`). Default is deny.
- **Secrets:** no API key is compiled into the APK. The Gemini key exists only as the Cloud Functions
  secret `GEMINI_API_KEY` and is used by the authenticated, App Check-protected `donorHealthAdvice` function.
- **Release signing:** production releases must be signed with a private keystore stored in GitHub Actions secrets.
  The repository `debug.keystore` is a public debug key and must never be used to publish updates.
- **CI:** unit tests, Android Lint, Firestore-rule emulator tests, Cloud Functions tests, `npm audit`,
  Gitleaks secret scanning, CodeQL and dependency review run on GitHub Actions. Actions are pinned to commit SHAs.
- **Web portal:** static site with a strict Content-Security-Policy, no cookies, no third-party scripts.

## Firebase configuration checklist (manual, one-time)

1. **Restrict the Android API key** in Google Cloud Console → APIs & Services → Credentials:
   application restriction = Android apps (`com.aistudio.blooddonor.alertbd` + release/debug SHA-1),
   API restriction = only the APIs the app uses (Firebase Auth, Cloud Firestore, Firebase Storage,
   Firebase Cloud Messaging, Firebase App Check, Cloud Functions).
2. **Enable App Check** (Play Integrity) in Firebase console and monitor first; enforcement is already
   requested by the `donorHealthAdvice` function.
3. **Deploy the rules** from `firestore.rules` and `storage.rules` (see `DEPLOYMENT.md`).
4. Store the Gemini key with `firebase functions:secrets:set GEMINI_API_KEY` and never in the app or repo.
5. Enable 2-step verification on the super-admin Google account.
