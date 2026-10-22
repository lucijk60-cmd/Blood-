# ব্লাড ডোনার অ্যালার্ট (Blood Donor Alert) 🩸

জরুরি রক্তের প্রয়োজনে রক্তদাতা ও গ্রহীতাদের দ্রুত সংযুক্ত করার জীবনরক্ষাকারী অ্যান্ড্রয়েড অ্যাপ্লিকেশন (Kotlin + Jetpack Compose + Firebase)।

---

## 🌐 Render.com - এ ডেপ্লয়মেন্ট সেটিংস (Static Site Settings)

Render-এ যদি আপনার প্রজেক্টটি **Static Site** হিসেবে পাবলিশ করতে চান (ওয়েব ল্যান্ডিং ও ডাউনলোড পেইজের জন্য), তবে নিচের মানগুলো হুবহু পূরণ করুন:

| ফিল্ডের নাম (Field Name) | কী লিখবেন (Value to Enter) | বিবরণ (Details) |
| :--- | :--- | :--- |
| **Root Directory** | *(খালি রাখুন / Leave Blank)* | প্রজেক্টের রুট ডিরেক্টরি থেকে ফাইল নেবে। কিছু লেখার প্রয়োজন নেই (Optional)। |
| **Build Command** | *(খালি রাখুন / Leave Blank)* | স্ট্যাটিক সাইটের জন্য কোনো বিল্ড কমান্ডের দরকার নেই। প্রয়োজনে `echo "Ready"` দিতে পারেন। |
| **Publish Directory** | `public` | এটি সবচেয়ে গুরুত্বপূর্ণ! এখানে `public` লিখবেন। আমাদের তৈরি করা `public/index.html` ফাইলটি লাইভ হবে। |

---

## 📱 অ্যান্ড্রয়েড অ্যাপ (APK / Bundle) তৈরি করার নিয়ম

এটি মূলত একটি **নেটিভ অ্যান্ড্রয়েড অ্যাপ**। আপনি এটি লোকাল বা সিআই (GitHub Actions)-এ বিল্ড করে সরাসরি আপনার মোবাইলে ইনস্টল করতে পারেন:

### ১. লোকাল মেশিন থেকে APK বিল্ড:
```bash
# Debug APK তৈরির জন্য:
./gradlew assembleDebug

# আউটপুট লোকেশন:
# app/build/outputs/apk/debug/app-debug.apk
```

### ২. প্রোডাকশন রিলিজ APK ও AAB বান্ডেল:
```bash
# Release APK & AAB:
./gradlew assembleRelease bundleRelease

# আউটপুট লোকেশন:
# app/build/outputs/apk/release/
# app/build/outputs/bundle/release/
```

### ৩. গিটহাব রিলিজ অটোমেশন (GitHub Actions):
প্রজেক্টে `.github/workflows/android-release.yml` কনফিগার করা আছে। গিটহাবে `v1.0.0` নামের কোনো ট্যাগ পুশ করলে অথবা অ্যাকশন মেনু থেকে "Run workflow" দিলে স্বয়ংক্রিয়ভাবে সাইনড APK তৈরি হয়ে GitHub Release-এ যোগ হয়ে যাবে।
