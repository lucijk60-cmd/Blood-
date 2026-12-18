# সোশ্যাল মিডিয়া / কমিউনিটি ফিড — ফিক্স রিপোর্ট

**সংস্করণ:** v1.12 (`versionCode` 13)  
**তারিখ:** 2026-12-18

## কী সমস্যা ছিল

কোডে কমিউনিটি ট্যাব ও Firestore snapshot listener আগে থেকেই ছিল। কিন্তু listener কোনো error দিলে স্ক্রিনে ব্যর্থতা দেখালেও নতুন করে query চালানোর উপায় ছিল না; ফলে নেটওয়ার্ক বা সাময়িক Firebase সমস্যার পর ব্যবহারকারী একই error-এ আটকে থাকতেন। একইভাবে permissions/rules, সাইন-ইন সেশন, আর নেটওয়ার্ক—কোন কারণে ফিড ব্যর্থ হয়েছে তা স্ক্রিনে পরিষ্কার ছিল না।

## কী পরিবর্তন করেছি

- `আবার চেষ্টা করুন` বোতাম যোগ করা হয়েছে; চাপলে Firestore snapshot listener নতুন করে শুরু হয়।
- Firestore-এর `PERMISSION_DENIED`, `UNAUTHENTICATED`, `UNAVAILABLE` এবং `DEADLINE_EXCEEDED` error-কে ব্যবহারকারীর জন্য সহজ বাংলা নির্দেশনায় দেখানো হয়। অপরিচিত backend error-এর কাঁচা বার্তা/তথ্য ব্যবহারকারীর সামনে দেখানো হয় না।
- Feed error code repository state-এ আলাদা রাখা হয়েছে, যেন error text-এর ভাষার ওপর নির্ভর করে ভুল diagnosis না হয়।
- Authenticated user-এর order-by-createdAt feed query-এর rules test যোগ করা হয়েছে; anonymous list query প্রত্যাখ্যাত হয়—এটিও পরীক্ষা করা হয়েছে।
- সংস্করণ 1.12 / code 13 করা হয়েছে, যাতে নতুন build পুরনো version-এর ওপর ইনস্টলযোগ্য হয়।

## যাচাই

- Android unit test: **25/25 পাস** (আগের 22 + নতুন 3 error-message test)।
- Firestore emulator rules: **19/19 পাস** (আগের 18 + authenticated/anonymous feed list test)।
- Debug APK build: সফল।

## গুরুত্বপূর্ণ: live Firebase backend এখনও যাচাই/ডেপ্লয় করা যায়নি

এই পরিবেশে Firebase CLI-তে authenticated session নেই (`firebase login` লাগবে)। ফলে আপনার project-এর named Firestore database-এ `firestore.rules` এবং `storage.rules` সর্বশেষ deploy আছে কি না, বা লাইভ feed-এ permission/query error হচ্ছে কি না—সরাসরি যাচাই করা যায়নি। Emulator test কেবল repository-র বর্তমান rules-কে পরীক্ষা করে; লাইভ project-এর অবস্থা নিশ্চিত করে না।

আপনি Firebase Console/নিজের authenticated terminal থেকে rules ও storage rules deploy করে v1.12 build চালিয়ে দেখুন। যদি আবার error আসে, নতুন UI-তে দেখানো কারণের স্ক্রিনশট দিন; সেটি `PERMISSION_DENIED`, login/session, না network/backend সমস্যা—আলাদা করে পরের ফিক্স নির্দিষ্ট করবে।
