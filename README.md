# ব্লাড ডোনার অ্যালার্ট (Blood Donor Alert)

জরুরি রক্তের প্রয়োজনে ৩০ কিলোমিটার ব্যাসার্ধের মধ্যে রক্তদাতা ও রোগীর পরিবারকে দ্রুত সংযুক্ত করার নেটিভ অ্যান্ড্রয়েড অ্যাপ্লিকেশন (**Kotlin + Jetpack Compose + Firebase**)।

## মূল বৈশিষ্ট্য

- **৩০ কিমি স্মার্ট সতর্কবার্তা:** নতুন আবেদন তৈরি হলে রক্তের গ্রুপ ও Haversine দূরত্ব মিলিয়ে নিকটস্থ সক্রিয় রক্তদাতাদের কাছে জরুরি পুশ ও ফোরগ্রাউন্ড অ্যালার্ট পৌঁছায়।
- **গুগল সাইন-ইন (Credential Manager):** নিরাপদ প্রমাণীকরণ ও প্রোফাইল ব্যবস্থাপনা (রক্তদাতা উপলভ্যতা ও নোটিফিকেশন টগলসহ)।
- **সরাসরি WhatsApp ও Google Maps:** প্রতিটি আবেদনে এক ট্যাপেই WhatsApp চ্যাট এবং হাসপাতালের GPS দিকনির্দেশনা।
- **অ্যাডমিন ও সুপার অ্যাডমিন নিয়ন্ত্রণ:** হোম ব্যানার সম্পাদনা, আবেদন পর্যবেক্ষণ এবং অ্যাডমিন তালিকা ব্যবস্থাপনা।
- **ডোনার স্বাস্থ্য পরামর্শ:** অফলাইন ক্লিনিক্যাল গাইড এবং ঐচ্ছিক Gemini API স্বাস্থ্য সহায়তা (`GEMINI_API_KEY` সেট করলে সক্রিয় হয়)।

## প্রজেক্ট স্ট্রাকচার

- `app/` — Kotlin + Jetpack Compose অ্যান্ড্রয়েড অ্যাপ (`com.aistudio.blooddonor.alertbd`, `versionCode = 4`, `versionName = "1.3"`)
- `firestore.rules` / `firebase-blueprint.json` / `firestore.test.js` — Firestore নিরাপত্তা নীতি ও পরীক্ষা
- `functions/` — Firebase Cloud Functions (নতুন রক্তের আবেদন তৈরি হলে `blood_alerts` ও `blood_group_<group>` টপিকে FCM পুশ নোটিফিকেশন)
- `public/` — Render Static Site-এর জন্য কম্প্যানিয়ন ওয়েব পোর্টাল

## লোকাল বিল্ড ও টেস্ট

```bash
# ইউনিট ও Robolectric টেস্ট
./gradlew :app:testDebugUnitTest

# Debug APK তৈরি
./gradlew assembleDebug

# Release APK ও AAB তৈরি (সাইনিন এনভায়রনমেন্ট ভেরিয়েবলসহ)
./gradlew assembleRelease bundleRelease
```

## GitHub Actions Secrets (CI/CD)

`.github/workflows/android-ci.yml` এবং `.github/workflows/android-release.yml` চালাতে রিপোজিটরির **Settings → Secrets and variables → Actions**-এ নিচের সিক্রেটগুলো যুক্ত করুন:

1. `GOOGLE_SERVICES_JSON_BASE64` — আপনার `app/google-services.json` ফাইলের Base64 এনকোডেড মান (যদি ফাইলটি রিপোতে না থাকে)।
2. `GEMINI_API_KEY` — *(ঐচ্ছিক)* ডোনার স্বাস্থ্য চ্যাটে লাইভ AI উত্তর চালু করতে।
3. `RELEASE_KEYSTORE_BASE64`, `STORE_PASSWORD`, `KEY_PASSWORD` — প্রোডাকশন রিলিজ স্বাক্ষরের জন্য।

> **নিরাপত্তা নোট:** পূর্বে কোনো ওয়ার্কফ্লো বা ফাইলে প্রকাশিত Firebase API key থেকে থাকলে Google Cloud Console-এ সেই key রোটেট বা Android package-এ সীমাবদ্ধ (restrict) করুন।

## Firebase ও Cloud Functions ডেপ্লয়মেন্ট

```bash
firebase deploy --only firestore:rules
cd functions && npm install && cd .. && firebase deploy --only functions
```

## Render.com স্ট্যাটিক ওয়েব পোর্টাল সেটিংস

- **Root Directory:** খালি রাখুন
- **Build Command:** খালি রাখুন
- **Publish Directory:** `public`
