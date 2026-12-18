# SocialSpace-অনুপ্রাণিত কমিউনিটি ফিড আপডেট

**অ্যাপ সংস্করণ:** v1.15 (`versionCode` 16)  
**তারিখ:** 2026-12-18  
**রেফারেন্স:** ব্যবহারকারীর দেওয়া SocialSpace মোবাইল স্ক্রিনশট

## স্ক্রিনশটের সঙ্গে মিলিয়ে UI

Community-তে কমপ্যাক্ট ব্র্যান্ড হেডার এবং নিচে **হোম / ফিড / তৈরি / প্রোফাইল**—চারটি navigation action যোগ করা হয়েছে। এই navigation কেবল Community খোলা থাকলে দেখায়; রক্তের আবেদন, স্বাস্থ্য ও অন্যান্য app flow-এর navigation আগের মতো থাকে।

পোস্ট কার্ডের ক্রম এখন **লেখকের পরিচিতি, সময় ও লোকেশন → বড় edge-to-edge ছবি → পছন্দ/মন্তব্য/শেয়ার/সংরক্ষণ → পছন্দের প্রকৃত সংখ্যা → ক্যাপশন → মন্তব্য দেখুন**। নিজের পোস্টের overflow menu থেকে Delete-ও রাখা হয়েছে। post-এর তৈরি-সময় থাকলে Bengali relative-time label দেখায়; timestamp না থাকলে “সময় উল্লেখ নেই” দেখায়। কোনো কৃত্রিম সময় বা sample post যোগ করা হয়নি। Home-এর Firebase preview, feed, All/My Posts filter, post composer এবং error/retry আচরণ অক্ষুণ্ণ আছে।

## Interaction ও ডেটা সীমা

Like state ও সংখ্যা Firestore-এর `social_posts/{postId}/likes/{uid}` documents থেকে আসে; count live listener দিয়ে দেখানো হয় এবং নতুন aggregate `likeCount` লেখা হয় না। মন্তব্য আগের Firestore dialog flow-তেই পড়া ও লেখা হয়। Share Android-এর system Sharesheet খুলে caption এবং বৈধ image URL শেয়ার করে। Bookmark এই ডিভাইসের private preferences-এ signed-in UID অনুসারে রাখা হয়; এটি অন্য ডিভাইসে sync হয় না। বর্তমান user/post model-এ profile-photo URL নেই বলে avatar-এ লেখকের নামের initial ব্যবহৃত হয়েছে। Reference demo-র sample identity, ছবি বা post content আমদানি করা হয়নি।

## যাচাই

| পরীক্ষা | ফল |
| --- | --- |
| Android unit tests | পাস; নতুন relative-time cases-সহ |
| Android lint | পাস |
| v1.15 debug APK build | সফল |
| Firestore Emulator rules tests | ২১/২১ পাস |
| `git diff --check` | পাস |

## APK

`BloodDonorAlert-v1.15-debug.apk` একটি debug-signed build; production/release signing নয়। SHA-256: `034020b031a3ad13a7ccd42571c24d02ab4a29854ebd0cfa1f2ede5bdeb2b92a`।

## বাকি যাচাই ও শর্ত

Firebase live rules deploy করা হয়নি—এই environment-এ Firebase CLI নেই। Emulator-এ rules পাস করলেও live Firebase project-এ sign-in, feed, likes/comments, count listener, image loading/upload এবং Android bottom navigation হাতে পরীক্ষা করা হয়নি। v1.15-এর likes/comments চালাতে merged `firestore.rules`-এর বর্তমান সংস্করণ Firebase project-এ deploy থাকতে হবে। এই রিপোর্ট কোনো “১০০% secure” দাবি করে না।
