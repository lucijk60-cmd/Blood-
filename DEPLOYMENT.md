# Deployment Guide — Blood Donor Alert

## 1. Requirements

- JDK 21 (Android build), Android SDK with `compileSdk 36`
- Node.js 20+ (Cloud Functions), Java 25 (only for the local Firebase emulator)
- Firebase CLI: `npm i -g firebase-tools`

## 2. Local Android build and tests

```bash
./gradlew :app:testDebugUnitTest      # unit tests (JUnit + Robolectric)
./gradlew :app:lintDebug              # Android Lint
./gradlew assembleDebug               # debug APK  -> app/build/outputs/apk/debug/
```

`app/google-services.json` contains only public Firebase client identifiers. For a different
Firebase project, replace it with the file downloaded from that project.

## 3. Firestore / Storage rules and emulator tests

```bash
# Rule tests against the Firebase emulator (needs Java 25 for firebase-tools 16)
npm ci
npm run test:rules

# Deploy the rules
firebase deploy --only firestore:rules,storage --project <your-project-id>
```

The named database is configured in `firebase.json` and `app/src/main/res/values/firebase_applet_config.xml`.
Change both if you use a different project.

## 4. Cloud Functions

```bash
cd functions
npm ci
node --test index.test.js            # unit tests
npm audit --omit=dev --audit-level=high
cd ..
firebase functions:secrets:set GEMINI_API_KEY   # paste the Gemini key when prompted
firebase deploy --only functions --project <your-project-id>
```

Functions are deployed to `europe-west1`:

| Function | Type | Purpose |
| -------- | ---- | ------- |
| `onEmergencyBloodRequestCreated` | Firestore trigger | Sends 30 km FCM alerts for new `requests` documents |
| `donorHealthAdvice` | Callable (auth + App Check + rate limit) | Gemini proxy for the donor health chat |
| `healthCheck` | HTTP | Simple status endpoint |

The callable function requires Firebase App Check to be enabled for the Android app; debug builds can
register a debug token from the Firebase console.

## 5. Android release signing (GitHub Actions)

Add these repository secrets under *Settings → Secrets and variables → Actions*:

| Secret | Required | Purpose |
| ------ | -------- | ------- |
| `RELEASE_KEYSTORE_BASE64` | Yes (release) | `base64 -w0 upload-key.jks` |
| `STORE_PASSWORD` | Yes (release) | Keystore password |
| `KEY_PASSWORD` | Yes (release) | Key password |
| `GOOGLE_SERVICES_JSON_BASE64` | No | Overrides the repository `app/google-services.json` |

The v1.16 APK produced for this task is a debug build. Do not publish it to an app store.
Create a production release only after Firebase and device checks pass and a private release key is configured.

Create a release by pushing a tag (`git tag v1.16 && git push origin v1.16`) or by running the
*Android Release Build* workflow manually. Debug builds are produced by *Android CI* on every push.

## 6. Web portal (Render)

The portal is a static site served from `public/`:

- **Root directory:** repository root
- **Build command:** *(empty)*
- **Publish directory:** `public`

`render.yaml` also declares the security headers (CSP, HSTS, `X-Frame-Options`, etc.).
`public/_headers` provides the same headers for Netlify/Cloudflare Pages.
