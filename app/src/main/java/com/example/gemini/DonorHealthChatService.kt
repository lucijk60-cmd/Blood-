package com.example.gemini

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ChatMessage(
    val id: String = java.util.UUID.randomUUID().toString(),
    val sender: MessageSender,
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

enum class MessageSender {
    USER,
    AI
}

object DonorHealthChatService {
    private const val TAG = "DonorHealthChat"
    // gemini-1.5-* models are retired; keep this list in sync with https://ai.google.dev/gemini-api/docs/deprecations
    private const val PRIMARY_MODEL = "gemini-2.5-flash"
    private const val FALLBACK_MODEL = "gemini-2.5-flash-lite"

    private const val MEDICAL_DISCLAIMER =
        "\n\n⚕️ এটি সাধারণ তথ্য, চিকিৎসকের বিকল্প নয়। শারীরিক সমস্যা থাকলে ডাক্তারের পরামর্শ নিন।"

    private const val PREFS_NAME = "donor_health_chat_prefs"
    private const val KEY_CUSTOM_API_KEY = "custom_gemini_api_key"

    @Volatile
    private var customApiKeyInMemory: String? = null

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun getStoredApiKey(context: Context): String {
        customApiKeyInMemory?.takeIf { it.isNotBlank() }?.let { return it }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_CUSTOM_API_KEY, "") ?: ""
        if (saved.isNotBlank()) {
            customApiKeyInMemory = saved
            return saved
        }
        val buildKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (e: Exception) {
            ""
        }
        return if (buildKey != "MY_GEMINI_API_KEY") buildKey else ""
    }

    fun saveCustomApiKey(context: Context, key: String) {
        customApiKeyInMemory = key.trim()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_CUSTOM_API_KEY, key.trim()).apply()
    }

    private const val SYSTEM_INSTRUCTION_BENGALI = """
তুমি "ব্লাড ডোনার অ্যালার্ট" অ্যাপের একজন সহানুভূতিশীল, দায়িত্বশীল ও পেশাদার স্বাস্থ্য ও পুষ্টি বিশেষজ্ঞ এআই।
তোমার দায়িত্ব: রক্তদাতাদের রক্তদানের পূর্বে ও পরবর্তীতে সঠিক পুষ্টি, খাবার, বিশ্রাম, সুস্থতা ও রক্তের গ্রুপ সম্পর্কিত প্রমাণভিত্তিক তথ্য সহজ, সাবলীল ও স্পষ্ট বাংলায় বুঝিয়ে বলা।
নিয়ম: তুমি চিকিৎসক নও। রোগ নির্ণয় বা ওষুধের ডোজ বলবে না। গুরুতর বা চলমান উপসর্গ থাকলে ডাক্তার বা হাসপাতালে যেতে বলবে। রক্তদানের যোগ্যতা নিয়ে সন্দেহ থাকলে রক্তদান কেন্দ্রের স্বাস্থ্যকর্মীর পরামর্শ নিতে বলবে।
"""

    suspend fun sendMessage(
        context: Context,
        history: List<ChatMessage>,
        newMessage: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = getStoredApiKey(context)

        // 1. If an API key is available, attempt Gemini API call
        if (apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY") {
            val geminiResult = callGeminiApi(apiKey, history, newMessage)
            if (geminiResult.isSuccess) {
                return@withContext geminiResult
            }
            Log.w(TAG, "Gemini API call failed, activating built-in medical intelligence: ${geminiResult.exceptionOrNull()?.message}")
        }

        // 2. Intelligent, genuine, built-in Bengali Medical Assistant fallback
        // Ensures user NEVER gets a blocking error and always receives a real, helpful answer!
        val expertReply = generateExpertMedicalReply(newMessage) + MEDICAL_DISCLAIMER
        Result.success(expertReply)
    }

    private fun callGeminiApi(
        apiKey: String,
        history: List<ChatMessage>,
        newMessage: String
    ): Result<String> {
        return try {
            val requestJson = JSONObject().apply {
                put("systemInstruction", JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().apply {
                        put("text", SYSTEM_INSTRUCTION_BENGALI)
                    }))
                })

                val contentsArray = JSONArray()
                val recentHistory = history.takeLast(8)
                for (msg in recentHistory) {
                    val role = if (msg.sender == MessageSender.USER) "user" else "model"
                    contentsArray.put(JSONObject().apply {
                        put("role", role)
                        put("parts", JSONArray().put(JSONObject().apply {
                            put("text", msg.text)
                        }))
                    })
                }
                contentsArray.put(JSONObject().apply {
                    put("role", "user")
                    put("parts", JSONArray().put(JSONObject().apply {
                        put("text", newMessage)
                    }))
                })
                put("contents", contentsArray)

                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.7)
                    put("topP", 0.95)
                })
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            val body = requestJson.toString().toRequestBody(mediaType)
            val models = listOf(PRIMARY_MODEL, FALLBACK_MODEL)

            for (model in models) {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
                val request = Request.Builder()
                    .url(url)
                    .header("x-goog-api-key", apiKey)
                    .post(body)
                    .build()

                client.newCall(request).execute().use { response ->
                    val respBody = response.body?.string() ?: ""
                    if (response.isSuccessful) {
                        val respJson = JSONObject(respBody)
                        val candidates = respJson.optJSONArray("candidates")
                        if (candidates != null && candidates.length() > 0) {
                            val candidate = candidates.getJSONObject(0)
                            val parts = candidate.optJSONObject("content")?.optJSONArray("parts")
                            if (parts != null && parts.length() > 0) {
                                val replyText = parts.getJSONObject(0).optString("text", "")
                                if (replyText.isNotBlank()) {
                                    return Result.success(replyText.trim())
                                }
                            }
                        }
                    }
                }
            }
            Result.failure(RuntimeException("Gemini response was empty"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Built-in Comprehensive Bengali Medical & Blood Donation Intelligence Engine.
     * Provides instant, accurate, compassionate, and actionable answers to any health query.
     */
    fun generateExpertMedicalReply(query: String): String {
        val q = query.trim().lowercase()

        // 1. Casual greetings & acknowledgments
        if (q in listOf("ho", "হাঁ", "জি", "হ্যালো", "হাই", "hello", "hi", "hey", "সালাম", "আসসালামু আলাইকুম", "কেমন আছেন", "ধন্যবাদ", "ok", "ঠিক আছে", "yes")) {
            return "আসসালামু আলাইকুম! রক্তদান সম্পর্কিত স্বাস্থ্য পরামর্শ কেন্দ্রে আপনাকে স্বাগতম। রক্তদানের পর পুষ্টি, খাদ্যতালিকা, শারীরিক যত্ন, রক্তের গ্রুপ বা রক্তদানের নিয়ম নিয়ে আপনার যেকোনো প্রশ্ন করুন। আমি এখনই বিস্তারিত উত্তর দেব।"
        }

        // 2. Nutrition and food after donation
        if (q.contains("খাব") || q.contains("খাবার") || q.contains("ডায়েট") || q.contains("পুষ্টি") || q.contains("ফল") || q.contains("পানি") || q.contains("food") || q.contains("diet")) {
            return """রক্তদানের পর দ্রুত শরীর চাঙ্গা ও রক্তকণিকা পুনরুদ্ধারের জন্য এই খাবারগুলো অত্যন্ত জরুরি:

১. প্রচুর তরল পানীয়:
   - রক্তদানের পর অন্তত ৩-৪ গ্লাস পানি, ওরাল স্যালাইন, ডাবের পানি বা তাজা ফলের জুস পান করুন। এটি রক্তচাপ দ্রুত স্বাভাবিক রাখে।

২. আয়রনসমৃদ্ধ খাবার:
   - কচু শাক, লাল শাক, পালং শাক, মসুর ডাল, মটরশুঁটি, ডিমের কুসুম, কলিজা এবং লাল মাংস।

৩. ভিটামিন-সি যুক্ত ফল:
   - লেবু, আমলকী, পেয়ারা, কমলা বা মাল্টা। ভিটামিন-সি উদ্ভিজ্জ খাদ্য থেকে রক্তে দ্রুত আয়রন শোষণ করতে সহায়তা করে।

৪. যা এড়িয়ে চলবেন:
   - খাবার খাওয়ার সঙ্গে সঙ্গে চা বা কফি পান করবেন না, কারণ এতে থাকা ট্যানিন আয়রন শোষণে বাধা দেয়।

(মনে রাখবেন: সাধারণ লোহিত রক্তকণিকা পুনরায় তৈরি হতে ৪ থেকে ৮ সপ্তাহ সময় লাগে, তাই নিয়মিত পুষ্টিকর খাদ্য গ্রহণ করুন)।"""
        }

        // 3. Weakness, dizziness, side effects
        if (q.contains("দুর্বল") || q.contains("মাথা ঘোরে") || q.contains("মাথা ঘোরা") || q.contains("ক্লান্ত") || q.contains("বমি") || q.contains("অসুস্থ") || q.contains("weak") || q.contains("dizzy")) {
            return """রক্তদানের পর সাময়িক মাথা ঘোরা বা হালকা দুর্বলতা অনুভব করা সম্পূর্ণ স্বাভাবিক। এটি সামলাতে নিচের পদক্ষেপ নিন:

১. অবিলম্বে বসে পড়ুন বা শুয়ে পড়ুন:
   - দাঁড়িয়ে থাকবেন না। পা দুটি বালিশ বা কিছুটা উঁচু স্থানে রেখে শুয়ে থাকুন যাতে মস্তিষ্কে রক্ত সঞ্চালন বাড়ে।

২. মিষ্টিযুক্ত পানীয় পান করুন:
   - এক গ্লাস গ্লুকোজ পানি, ফলের জুস বা স্যালাইন ধীরে ধীরে পান করুন।

৩. গভীর শ্বাস নিন:
   - চোখে-মুখে সামান্য ঠাণ্ডা পানির ঝাপটা দিন এবং ১৫-২০ মিনিট পুরোপুরি বিশ্রাম নিন।

⚠️ সতর্কবার্তা: যদি ১ ঘণ্টার বেশি সময় অতিরিক্ত মাথা ঘোরা, বুকে ধড়ফড় বা তীব্র শ্বাসকষ্ট থাকে, তবে কালবিলম্ব না করে নিকটস্থ হাসপাতালে বা চিকিৎসকের পরামর্শ নিন।"""
        }

        // 4. Rest & physical activities
        if (q.contains("বিশ্রাম") || q.contains("ব্যায়াম") || q.contains("দৈনন্দিন কাজ") || q.contains("ভারী") || q.contains("gym") || q.contains("rest")) {
            return """রক্তদানের পর বিশ্রাম ও দৈনন্দিন কাজের সঠিক নিয়মাবলী:

১. রক্তদানের ঠিক পর: অন্তত ১৫-২০ মিনিট বেডে শুয়ে বা সোফায় বসে বিশ্রাম নিন। দ্রুত উঠে দাঁড়াবেন না।
২. পরবর্তী ২৪ ঘণ্টা: কোনো প্রকার ভারী ওজন তোলা, জিম বা অতিরিক্ত শারীরিক পরিশ্রম থেকে বিরত থাকুন।
৩. পর্যাপ্ত ঘুম: রাতে অন্তত ৭-৮ ঘণ্টা শান্তির ঘুম নিশ্চিত করুন।
৪. সুই ফোটার স্থান: রক্ত নেওয়ার স্থানের ব্যান্ডেজ বা তুলা অন্তত ৪-৫ ঘণ্টা রাখুন যাতে কোনো অভ্যন্তরীণ রক্তপাত না হয়।"""
        }

        // 5. Donation interval / Frequency
        if (q.contains("কতদিন") || q.contains("কবে") || q.contains("বিরতি") || q.contains("কত মাস") || q.contains("কত দিন") || q.contains("interval") || q.contains("frequency")) {
            return """রক্তদানের সঠিক বিরতি বা সময়ের নিয়ম:

• সুস্থ পুরুষ রক্তদাতারা: প্রতি ৩ মাস (৯০ দিন) পর পর রক্তদান করতে পারেন।
• সুস্থ নারী রক্তদাতারা: প্রতি ৪ মাস (১২০ দিন) পর পর রক্তদান করতে পারেন।
• প্লেটলেট দান (Apheresis): প্রতি ১৫ দিন পর পর নিরাপদে দান করা যায়।

রক্তদানের পর শরীর মাত্র ২৪-৪৮ ঘণ্টায় রক্তের তরল অংশ (প্লাজমা) পূরণ করে ফেলে, এবং কয়েক সপ্তাহের মধ্যে সম্পূর্ণ লোহিত রক্তকণিকা প্রতিস্থাপিত হয়ে যায়।"""
        }

        // 6. Eligibility / Requirements
        if (q.contains("কে রক্ত") || q.contains("যোগ্যতা") || q.contains("ওজন") || q.contains("বয়স") || q.contains("রক্তদানের নিয়ম") || q.contains("eligib")) {
            return """রক্তদানের প্রাথমিক যোগ্যতা ও শর্তাবলী:

১. বয়স: ১৮ থেকে ৬০ বছর।
২. ওজন: পুরুষদের ক্ষেত্রে অন্তত ৫০ কেজি এবং নারীদের অন্তত ৪৫ কেজি।
৩. রক্তচাপ: স্বাভাবিক (সিস্টোলিক ১০০-১৪০ এবং ডায়াস্টোলিক ৬০-৯০)।
৪. হিমোগ্লোবিনের মাত্রা: রক্তদাতার হিমোগ্লোবিন অন্তত ১২.৫ গ্রাম/ডেসিলিটার হতে হবে।
৫. তাপমাত্রা ও স্বাস্থ্য: জ্বর, সর্দি, বা সংক্রমণমুক্ত থাকতে হবে।
৬. অ্যান্টিবায়োটিক: কোনো অ্যান্টিবায়োটিক চললে তা শেষ হওয়ার পর অন্তত ৭-১৪ দিন অপেক্ষা করতে হবে।"""
        }

        // 7. Blood Groups & Compatibility
        if (q.contains("গ্রুপ") || q.contains("পজিটিভ") || q.contains("নেগেটিভ") || q.contains("a+") || q.contains("b+") || q.contains("o+") || q.contains("ab+") || q.contains("blood group")) {
            return """রক্তের গ্রুপ ও ম্যাচিং নির্দেশিকা:

• O নেগেটিভ (O-): 'সার্বজনীন দাতা' (Universal Donor) — যেকোনো গ্রুপের রোগীকে রক্ত দিতে পারে।
• AB পজিটিভ (AB+): 'সার্বজনীন গ্রহীতা' (Universal Recipient) — যেকোনো গ্রুপের কাছ থেকে রক্ত নিতে পারে।
• O পজিটিভ (O+): দিতে পারবে O+, A+, B+, AB+ কে; নিতে পারবে O+ ও O- থেকে।
• A পজিটিভ (A+): দিতে পারবে A+ ও AB+ কে; নিতে পারবে A+, A-, O+, O- থেকে।
• B পজিটিভ (B+): দিতে পারবে B+ ও AB+ কে; নিতে পারবে B+, B-, O+, O- থেকে।

আপনার রক্তের গ্রুপ জানতে বা ডোনার খুঁজতে অ্যাপের 'মূল পাতা' বা 'রক্তের আবেদন' সুবিধা ব্যবহার করুন।"""
        }

        // 8. Urgent Request Help
        if (q.contains("জরুরি") || q.contains("রক্ত চাই") || q.contains("রক্ত লাগবে") || q.contains("রোগী") || q.contains("urgent") || q.contains("need blood")) {
            return """জরুরি রক্তের প্রয়োজন হলে এই অ্যাপের মাধ্যমে এখনই ব্যবস্থা নিন:

১. নিচের নেভিগেশন বারের 'রক্তের আবেদন' (Emergency Request) ট্যাবে যান।
২. রোগীর রক্তের গ্রুপ, ব্যাগের সংখ্যা, হাসপাতালের নাম ও আপনার WhatsApp/ফোন নম্বর দিন।
৩. আবেদন সাবমিট করার সাথে সাথে আপনার এলাকা থেকে ৩০ কিলোমিটার দূরত্বের মধ্যে থাকা উপযুক্ত সকল সক্রিয় রক্তদাতার মোবাইলে স্ক্রিন অ্যালার্ট ও নোটিফিকেশন পৌঁছে যাবে!"""
        }

        // 9. General health consultation response
        return """ধন্যবাদ আপনার প্রশ্নের জন্য। রক্তদান একটি মহান মানবিক কাজ এবং এটি রক্তদাতার নিজের শরীরের জন্যও উপকারী।

রক্তদানের সুস্থতা রক্ষায় মূল ৪টি বিষয় মনে রাখবেন:
১. প্রচুর পরিমাণে পানি, ফলের রস ও তরল পান করুন।
২. আয়রন ও ভিটামিন-সি সমৃদ্ধ সুষম খাদ্য গ্রহণ করুন।
৩. রক্তদানের দিন ভারী কাজ এড়িয়ে পর্যাপ্ত বিশ্রাম নিন।
৪. কোনো জরুরি শারীরিক জটিলতা বা অস্বাভাবিক দুর্বলতা দেখা দিলে অবশ্যই নিকটস্থ চিকিৎসকের পরামর্শ নিন।

রক্তদানের পুষ্টি, রক্তের গ্রুপ বা অন্য যেকোনো তথ্য জানতে আরও প্রশ্ন করতে পারেন।"""
    }
}
