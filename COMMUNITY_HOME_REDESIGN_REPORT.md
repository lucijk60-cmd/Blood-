# হোম ও কমিউনিটি মিডিয়া সমন্বয় প্রতিবেদন

**সংস্করণ:** v1.14 (`versionCode` 15)
**তারিখ:** 2026-12-18

## কী পরিবর্তন হয়েছে

Home এখন জরুরি রক্তের আবেদন ও সক্রিয় আবেদনগুলোর সঙ্গে Firebase-এ থাকা সাম্প্রতিক কমিউনিটি পোস্টের preview দেখায়। preview-তে আসল পোস্টের লেখক, ক্যাপশন এবং নিরাপদ URL-সহ ছবি দেখানো হয়। “সব দেখুন” থেকে বর্তমান Community feed খোলা যায়। কোনো sample post বা কৃত্রিম donor identity যোগ করা হয়নি।

জরুরি রক্তের আবেদন তৈরির CTA, notification ও GPS readiness, admin banner, দূরত্ব ও blood-group filters, request card-এর WhatsApp/Maps/fulfil/cancel actions, profile, health chat এবং role-gated admin navigation অক্ষুণ্ণ আছে।

Community feed-এ আগের Firebase-backed লেখা/ছবির post create, image upload, All/My Posts filter এবং নিজের post delete সুবিধা রয়েছে। এখন প্রতিটি post-এ signed-in user নিজের like সংরক্ষণ বা সরাতে পারেন; comment dialog-এ comment live load হয় এবং লেখা যায়। Like `social_posts/{postId}/likes/{uid}`-এ, comment `social_posts/{postId}/comments/{commentId}`-এ থাকে।

Firestore rules-এ user-কে শুধু নিজের like document তৈরি/মুছতে দেওয়া হয়েছে। অন্যের পরিচয়ে comment লেখা নিষিদ্ধ; comment ১,০০০ অক্ষরে সীমাবদ্ধ, এবং email field গ্রহণ করা হয় না। App-এর social data Firestore-এ থাকে; React demo-র browser `localStorage` ব্যবহার করা হয়নি।

React demo-র sample data, browser persistence এবং অনুপস্থিত backend-নির্ভর follow, bookmark, video upload বা aggregate like counter নকল করা হয়নি। বর্তমান `likeCount` field update করা হয় না; পছন্দের অবস্থা প্রতিটি signed-in user-এর document থেকে আসে।

## যাচাই

- Android unit tests: **২৭/২৭ পাস**।
- Android lint: **পাস**।
- Debug APK build: **সফল**।
- Firestore Emulator rules tests: **২১/২১ পাস**, যার মধ্যে per-user likes এবং comment validation আছে।
- `git diff --check`: **পাস**।

**APK:** `BloodDonorAlert-v1.14-debug.apk` — ২৮ MB
**SHA-256:** `afaa8bd8c4a04005bf15a836a5c461bad0f59735f68dd9c6be66f04c66b74c8d`

এটি debug-signed APK; production/release key দিয়ে সাইন করা নয়। কোনো বাস্তব Android ডিভাইসে sign-in, media upload বা live Firebase interaction পরীক্ষা করা হয়নি। Firebase CLI authenticated ছিল না, তাই live project-এ নতুন `firestore.rules` deploy হয়েছে বলে দাবি করা হচ্ছে না। নতুন like/comment চালাতে project-এর Firestore rules deploy করতে হবে।
