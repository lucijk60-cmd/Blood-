# Blood Donor Alert v1.16 — প্রোডাকশন প্রস্তুতি প্রতিবেদন

**বর্তমান ফল:** v1.16 (`versionCode 17`) Android debug APK তৈরি হয়েছে। Feed, notification, login ও Admin Panel-সংক্রান্ত কোড পরিবর্তনগুলো স্থানীয় পরীক্ষায় যাচাই হয়েছে। Firebase-এর live rules বা Cloud Functions deploy করা হয়নি, এবং বাস্তব Android device-এ FCM পরীক্ষা হয়নি। তাই এই build-কে production-ready বা app-store release বলা যাচ্ছে না।

## যে সমস্যাগুলো সংশোধন করা হয়েছে

- **রক্তের আবেদন feed:** Firestore listener-এর প্রথম callback ১৫ সেকেন্ডে না এলে UI এখন ত্রুটি দেখায়। ব্যবহারকারী “আবার চেষ্টা করুন” চাপলে listener নতুন করে চালু হয়। একটি malformed document পুরো feed-কে চিরকাল Loading-এ আটকে রাখবে না; সব document-ই malformed হলে feed স্পষ্ট data-format error দেখায়। খালি Firestore ফলকে খালি তালিকা হিসেবেই দেখানো হয়—নমুনা আবেদন যোগ করা হয়নি।
- **পুশ নোটিফিকেশন:** Cloud Function যেহেতু donor-এর সম্মতি, রক্তের মিল ও দূরত্ব যাচাই করে targeted push পাঠায়, Android FCM handler আর cold start-এর খালি/stale profile cache দিয়ে সেটি বাদ দেয় না। Notification permission, app-level notification setting ও জরুরি channel-এর অবস্থা আলাদা করে শনাক্ত হয়। Notification পোস্ট সফল হলেই request ID dedupe তালিকায় যায়; ব্যর্থ হলে পরের listener/app-resume প্রচেষ্টায় retry করা যায়। Settings বন্ধ থাকলে ব্যবহারকারীকে সংশ্লিষ্ট Android settings-এ পাঠানো হয়।
- **Cloud Function:** FCM TTL অ্যাপের ৩০ মিনিটের freshness window-এর সঙ্গে মেলানো হয়েছে। সাময়িক FCM server/quota failure হলে Firestore event retry চালু করা হয়েছে। স্থায়ী token failure হলে পুরোনো token আগের মতোই বাদ দেওয়া হয়। Legacy profile-এ opt-in field অনুপস্থিত থাকলে পরের sign-in-এ app-এর বিদ্যমান default অনুযায়ী field দুটো লেখা হয়। ব্যবহারকারী স্পষ্টভাবে `false` করে থাকলে সেই মান বদলানো হয় না।
- **Login:** সাইন-ইন অবস্থায় থাকা ব্যবহারকারীর জন্য কেবল Auth screen-এ light theme এবং pure-white canvas প্রয়োগ হয়েছে। অন্য screen-এর system dark mode অপরিবর্তিত।
- **Admin নিরাপত্তা:** unverified email হলে client-এ admin tab দেখানো হয় না। Firestore-এ app update/APK প্রকাশের config এখন verified super-admin-এ সীমিত। Admin banner image ও click URL-এ HTTPS বাধ্যতামূলক।
- **নমুনা alert:** আগের diagnostic button বাস্তব রোগী, ফোন নম্বর ও হাসপাতালের ভুয়া তথ্য দিয়ে alert দেখাত। সেটি এখন কেবল এই ডিভাইসে সাধারণ “নোটিফিকেশন পরীক্ষা” বার্তা দেখায় এবং প্রকৃত delivery status জানায়। এটি donor-দের কাছে broadcast নয়।
- **সংস্করণ ও নথি:** app metadata v1.16/code 17 করা হয়েছে। পুরোনো v1.11 support ও tag উদাহরণ হালনাগাদ হয়েছে।

## Admin Panel চালানোর নিয়ম

1. **Super-admin account:** `jabedbsjb5.ss@gmail.com` দিয়ে Google sign-in করুন। Firebase Auth-এ email verified থাকতে হবে। এই account-এ 2-step verification চালু রাখুন।
2. **Panel খোলা:** যাচাইকৃত admin account দিয়ে sign-in করলে Home-এর admin icon অথবা navigation-এর **অ্যাডমিন** অংশ খুলুন। Super-admin হিসেবে নিজের label-এ **সুপার** দেখবেন।
3. **সাধারণ admin যোগ করা:** super-admin হিসেবে panel-এর **অ্যাডমিন** tab খুলে ব্যক্তির verified email লিখে **যোগ করুন** চাপুন। ওই ব্যক্তিকে একই verified email দিয়ে sign-in করতে হবে। অপসারণের জন্য তালিকার delete icon ব্যবহার করুন।
4. **দৈনন্দিন নিয়ন্ত্রণ:** admin panel থেকে Home banner-এর লেখা/ছবি/link/দৃশ্যমানতা বদলানো যায়, সক্রিয় আবেদন দেখা ও fulfilled/deleted করা যায়, এবং donor directory-তে খোঁজা যায়। Directory-তে ফোন নম্বর ও এলাকা থাকতে পারে; কেবল বিশ্বস্ত, প্রয়োজনমতো সীমিত admin-কে access দিন।
5. **অধিকার সীমা:** সাধারণ admin banner ও request moderation করতে পারে। Admin grant/revoke এবং app-update config কেবল super-admin-এর জন্য। App-update APK publish করার আলাদা UI নেই; সেটি Firestore config এবং release pipeline দিয়ে পরিচালিত হয়।
6. **Notification পরীক্ষা:** panel/profile-এর diagnostic button শুধু বর্তমান device-এ local notification দেখায়। বাস্তব alert যায় নতুন ACTIVE request-এর জন্য Cloud Function trigger থেকে; diagnostic button দিয়ে FCM delivery যাচাই হয় না।

Admin-দের request delete করার আগে confirmation/audit trail এখনও নেই। Firestore rules-এ request-এর রোগী/যোগাযোগ/অবস্থান-তথ্য যে কোনো signed-in ব্যবহারকারী list করতে পারে—এটি বর্তমান product access policy; production-এ এই তথ্য-দৃশ্যমানতা গ্রহণযোগ্য কি না আলাদা সিদ্ধান্ত দরকার।

## স্বয়ংক্রিয় যাচাই

| যাচাই | ফল |
| --- | --- |
| Android unit tests | ২৮/২৮ পাস |
| Android Lint | সফল; warning আছে, lint error নেই |
| Android debug APK build | সফল; APK প্রায় ২৮ MB |
| Firestore rules emulator | ২২/২২ পাস; নতুন HTTPS ও admin update permission test অন্তর্ভুক্ত |
| Cloud Functions unit tests | ৪/৪ পাস |
| Git diff whitespace check | পাস |

Functions test এই পরিবেশে Node.js 22 দিয়ে চলেছে, কিন্তু deploy runtime `functions/package.json`-এ Node.js 20। Test pass হলেও release CI/deploy-তে নির্ধারিত Node 20 দিয়ে আবার চালাতে হবে।

## Production release-এর আগে বাকি কাজ

- **Live Firebase:** Firebase CLI-তে কোনো authenticated account নেই। `firestore.rules` এবং `functions/index.js` production project-এ deploy হয়নি। App ও Functions-এর Firebase project এবং named Firestore database মিলে কি না, live App Check/API-key restrictions, rules, donor data ও Functions log Firebase console থেকে যাচাই করতে হবে। Live configuration অনুমান করে কোনো deploy করা হয়নি।
- **Google sign-in:** বর্তমান local debug keystore-এর SHA-1 Firebase project-এ থাকা Android OAuth fingerprint-এর সঙ্গে মেলে না। Debug sign-in পরীক্ষা করতে প্রকৃত debug SHA-1/SHA-256 Firebase-এ নিবন্ধন করে নতুন `google-services.json` নিতে হবে। Release/upload key ও Play App Signing certificate-ও নিবন্ধন করতে হবে। Google Auth provider, OAuth consent ও live credentials এই পরিবেশে যাচাই হয়নি।
- **Release signing:** workspace-এ শুধু public debug keystore আছে; private production release keystore নেই। এই APK debug-signed, Play Store/AppGallery release হিসেবে ব্যবহার করবেন না।
- **বাস্তব ডিভাইস:** Android 13+ permission allow/deny, app/channel notification বন্ধ, process-killed/background/Doze, token rotation, Play Services ও network পরিবর্তনের মধ্যে FCM delivery/action পরীক্ষা বাকি। Android 14+ এ foreground-service/boot সীমাবদ্ধতার কারণে app-এর background delivery FCM ও সঠিক deployed trigger-এর ওপর নির্ভর করে।
- **Google Play:** private release signing, Play App Signing, store listing/privacy/data-safety declarations, policy review এবং production test track বাকি।
- **Apple App Store:** repository-তে iOS app target নেই। iOS client, Apple sign-in/Auth ও iOS push infrastructure ছাড়া App Store build প্রকাশ সম্ভব নয়।
- **Huawei AppGallery:** বর্তমান app Google Play Services/Firebase FCM নির্ভর। GMS-বিহীন Huawei device-এ push ও Google sign-in নিশ্চিত নয়; HMS Push Kit, HMS location/sign-in compatibility এবং আলাদা device QA দরকার।

## তৈরি করা ফাইল

- Android install/test artifact: `BloodDonorAlert-v1.16-debug.apk`
- এই প্রতিবেদন: `PRODUCTION_READINESS_REPORT_BN.md`

APK-টি debug build; এটি live Firebase deploy, store certification বা real-device FCM test-এর বিকল্প নয়।
