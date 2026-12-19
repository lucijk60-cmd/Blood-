# ব্লাড ডোনার অ্যালার্ট (Blood Donor Alert)

জরুরি রক্তের প্রয়োজনে ৩০ কিলোমিটার ব্যাসার্ধের মধ্যে রক্তদাতা ও রোগীর পরিবারকে দ্রুত সংযুক্ত করার নেটিভ অ্যান্ড্রয়েড অ্যাপ্লিকেশন (**Kotlin + Jetpack Compose + Firebase**)।

বর্তমান সংস্করণ: **v1.16** (`versionCode = 17`, প্যাকেজ `com.aistudio.blooddonor.alertbd`)

## মূল বৈশিষ্ট্য

- **৩০ কিমি স্মার্ট সতর্কবার্তা:** নতুন আবেদন তৈরি হলে রক্তের গ্রুপ ও Haversine দূরত্ব মিলিয়ে নিকটস্থ সক্রিয় রক্তদাতাদের কাছে জরুরি পুশ ও ফোরগ্রাউন্ড অ্যালার্ট পৌঁছায়।
- **গুগল সাইন-ইন (Credential Manager):** নিরাপদ প্রমাণীকরণ ও প্রোফাইল ব্যবস্থাপনা (রক্তদাতা উপলভ্যতা ও নোটিফিকেশন টগলসহ)।
- **সরাসরি WhatsApp ও Google Maps:** প্রতিটি আবেদনে এক ট্যাপেই WhatsApp চ্যাট এবং হাসপাতালের GPS দিকনির্দেশনা।
- **রক্ত ও কমিউনিটি মিডিয়া একসাথে:** Home-এ জরুরি CTA ও সক্রিয় আবেদনের পাশে Firebase-এ থাকা সাম্প্রতিক পোস্টের preview। SocialSpace রেফারেন্স-অনুপ্রাণিত Community feed-এ লেখক/সময়/লোকেশনসহ পোস্ট কার্ড, বড় ছবি, live পছন্দ-গণনা, মন্তব্য, share, এই ডিভাইসে bookmark, নতুন পোস্ট তৈরির শর্টকাট এবং সবার পোস্ট/আমার পোস্ট ফিল্টার রয়েছে।
- **অ্যাডমিন ও সুপার অ্যাডমিন নিয়ন্ত্রণ:** হোম ব্যানার সম্পাদনা, আবেদন পর্যবেক্ষণ এবং অ্যাডমিন তালিকা ব্যবস্থাপনা।
- **ডোনার স্বাস্থ্য পরামর্শ:** অফলাইন ক্লিনিক্যাল গাইড এবং লাইভ Gemini উত্তর যা একটি সুরক্ষিত Cloud Function প্রক্সির মাধ্যমে আসে — **অ্যাপের ভেতরে কোনো API key নেই**।
- **ইন-অ্যাপ আপডেট:** অ্যাডমিন যে সংস্করণ প্রকাশ করেন তার APK লিংক অবশ্যই HTTPS হতে হয়।

## প্রজেক্ট স্ট্রাকচার

| পথ | বিবরণ |
| --- | --- |
| `app/` | Kotlin + Jetpack Compose অ্যান্ড্রয়েড অ্যাপ |
| `firestore.rules`, `storage.rules` | Firestore ও Cloud Storage নিরাপত্তা নীতি (default deny) |
| `firestore.test.js` | Firebase Emulator দিয়ে rules পরীক্ষা |
| `functions/` | Cloud Functions (৩০ কিমি FCM অ্যালার্ট, `donorHealthAdvice` Gemini প্রক্সি, health check) |
| `functions/index.test.js` | Cloud Functions ইউনিট টেস্ট |
| `public/` | Render Static Site-এর জন্য কম্প্যানিয়ন ওয়েব পোর্টাল (CSP হেডার সহ) |
| `render.yaml`, `public/_headers` | ওয়েব হোস্টিং ও নিরাপত্তা হেডার |
| `SECURITY.md` | নিরাপত্তা নীতি ও Firebase কনফিগারেশন চেকলিস্ট |
| `DEPLOYMENT.md` | বিল্ড, Firebase ও রিলিজ ডেপ্লয়মেন্ট নির্দেশিকা |
| `SECURITY_AUDIT_REPORT.md` | সর্বশেষ নিরাপত্তা অডিট প্রতিবেদন |
| `UPDATE_REPORT.md` | এই আপডেটে কী কী পরিবর্তন হয়েছে |
| `SOCIAL_MEDIA_FIX_REPORT.md` | কমিউনিটি ফিড retry/error diagnosis ফিক্স ও যাচাই |
| `COMMUNITY_HOME_REDESIGN_REPORT.md` | Home ও Community UI সমন্বয় এবং যাচাই |
| `SOCIALSPACE_FEED_UPDATE_REPORT.md` | SocialSpace রেফারেন্স-অনুপ্রাণিত v1.15 feed layout ও যাচাই |

## লোকাল বিল্ড ও টেস্ট

```bash
# ইউনিট টেস্ট
./gradlew :app:testDebugUnitTest

# Android Lint
./gradlew :app:lintDebug

# Debug APK
./gradlew assembleDebug

# Release APK ও AAB (সাইনিং এনভায়রনমেন্ট ভেরিয়েবলসহ)
./gradlew assembleRelease bundleRelease
```

```bash
# Firestore rules টেস্ট (firebase-tools 16-এর জন্য JDK 25 প্রয়োজন)
npm ci
npm run test:rules

# Cloud Functions টেস্ট ও অডিট
cd functions && npm ci && node --test index.test.js && npm audit --omit=dev
```

## GitHub Actions

| ওয়ার্কফ্লো | কাজ |
| --- | --- |
| `android-ci.yml` | ইউনিট টেস্ট, Android Lint, debug/release APK বিল্ড, rules টেস্ট, Functions টেস্ট ও `npm audit` |
| `android-release.yml` | ট্যাগ (`v*`) বা ম্যানুয়াল রিলিজে সাইনকৃত APK/AAB, SHA256SUM সহ GitHub Release |
| `security.yml` | Gitleaks সিক্রেট স্ক্যান, CodeQL স্ট্যাটিক অ্যানালাইসিস, Dependency Review |
| `generate-keystore.yml` | পাবলিক debug keystore পুনরুত্পাদন ও SHA-1 ফিঙ্গারপ্রিন্ট দেখা |

সব থার্ড-পার্টি action নির্দিষ্ট commit SHA-এ পিন করা। **Settings → Secrets and variables → Actions**-এ প্রয়োজনীয় সিক্রেট:

| সিক্রেট | প্রয়োজন | কাজ |
| --- | --- | --- |
| `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` | রিলিজের জন্য আবশ্যক | প্রোডাকশন স্বাক্ষর |
| `GOOGLE_SERVICES_JSON_BASE64` / `GOOGLE_SERVICES_JSON` | ঐচ্ছিক | `app/google-services.json` ওভাররাইড |
| `GEMINI_API_KEY` | না | এখন Cloud Functions সিক্রেট হিসেবে সেট করতে হয় (`firebase functions:secrets:set`) |

> `app/google-services.json` শুধু পাবলিক Firebase ক্লায়েন্ট আইডেন্টিফায়ার ধারণ করে (প্যাকেজ নাম, প্রজেক্ট আইডি, ক্লায়েন্ট API key)। এটি সার্ভার সিক্রেট নয়; তবে Google Cloud Console-এ API key-টি Android অ্যাপ ও SHA-1-এ সীমাবদ্ধ (restrict) করা উচিত — বিস্তারিত `SECURITY.md`-তে।

## Firebase ও Cloud Functions ডেপ্লয়মেন্ট

বিস্তারিত `DEPLOYMENT.md` দেখুন। সংক্ষেপে:

```bash
firebase deploy --only firestore:rules,storage
firebase functions:secrets:set GEMINI_API_KEY
firebase deploy --only functions
```

## Render.com ওয়েব পোর্টাল সেটিংস

- **Root Directory:** খালি রাখুন
- **Build Command:** খালি রাখুন
- **Publish Directory:** `public`
