package com.example.gemini

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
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
    val isLiveAi: Boolean = false,
    val isOfflineGuide: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

enum class MessageSender {
    USER,
    AI
}

data class HealthAdviceResponse(
    val text: String,
    val isLiveAi: Boolean,
    val statusNote: String? = null
)

object DonorHealthChatService {
    private const val TAG = "DonorHealthChat"
    private const val PRIMARY_MODEL = "gemini-2.5-flash"
    private const val FALLBACK_MODEL = "gemini-2.0-flash"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    fun hasConfiguredApiKey(): Boolean {
        val buildKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (_: Exception) {
            ""
        }
        return buildKey.isNotBlank() && buildKey != "MY_GEMINI_API_KEY"
    }

    private const val SYSTEM_INSTRUCTION_BENGALI = """
তুমি "ব্লাড ডোনার অ্যালার্ট" অ্যাপের একজন সহানুভূতিশীল, দায়িত্বশীল ও পেশাদার স্বাস্থ্য ও পুষ্টি পরামর্শক।
তোমার দায়িত্ব: রক্তদাতাদের রক্তদানের পূর্বে ও পরবর্তীতে সঠিক পুষ্টি, খাবার, বিশ্রাম, সুস্থতা ও রক্তের গ্রুপ সম্পর্কিত প্রমাণভিত্তিক তথ্য সহজ, সাবলীল ও স্পষ্ট বাংলায় বুঝিয়ে বলা।
"""

    suspend fun sendMessage(
        history: List<ChatMessage>,
        newMessage: String
    ): Result<HealthAdviceResponse> = withContext(Dispatchers.IO) {
        val buildKey = try {
            BuildConfig.GEMINI_API_KEY
        } catch (_: Exception) {
            ""
        }

        if (buildKey.isNotBlank() && buildKey != "MY_GEMINI_API_KEY") {
            val geminiResult = callGeminiApi(buildKey, history, newMessage)
            if (geminiResult.isSuccess) {
                return@withContext Result.success(
                    HealthAdviceResponse(
                        text = geminiResult.getOrThrow(),
                        isLiveAi = true
                    )
                )
            }
            val errMsg = geminiResult.exceptionOrNull()?.localizedMessage ?: "সার্ভার সংযোগ ব্যর্থ"
            Log.w(TAG, "Live Gemini request failed: $errMsg")
            return@withContext Result.success(
                HealthAdviceResponse(
                    text = getOfflineDonationGuide(newMessage),
                    isLiveAi = false,
                    statusNote = "লাইভ এআই সার্ভিসে সাময়িক সংযোগ পাওয়া যায়নি ($errMsg)। নিচে অফলাইন রক্তদান নির্দেশিকা দেখানো হলো।"
                )
            )
        }

        Result.success(
            HealthAdviceResponse(
                text = getOfflineDonationGuide(newMessage),
                isLiveAi = false,
                statusNote = "বর্তমানে অফলাইন রক্তদান স্বাস্থ্য নির্দেশিকা চালু রয়েছে।"
            )
        )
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

            var lastError = "কোনো উত্তর পাওয়া যায়নি"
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
                    } else {
                        lastError = "HTTP ${response.code}"
                    }
                }
            }
            Result.failure(RuntimeException(lastError))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Clearly-labeled curated offline Bengali Blood Donation Health & Nutrition Guide.
     */
    fun getOfflineDonationGuide(query: String): String {
        val q = query.trim().lowercase()

        if (q in listOf("ho", "হাঁ", "জি", "হ্যালো", "হাই", "hello", "hi", "hey", "সালাম", "আসসালামু আলাইকুম", "কেমন আছেন", "ধন্যবাদ", "ok", "ঠিক আছে", "yes")) {
            return "আসসালামু আলাইকুম! রক্তদান স্বাস্থ্য ও পুষ্টি নির্দেশিকায় আপনাকে স্বাগতম। রক্তদানের পর খাবার, বিশ্রাম, দুর্বলতা সামলানো, যোগ্যতা বা রক্তের গ্রুপ ম্যাচিং নিয়ে নিচের প্রশ্নগুলো জিজ্ঞেস করতে পারেন।"
        }

        if (q.contains("খাব") || q.contains("খাবার") || q.contains("ডায়েট") || q.contains("পুষ্টি") || q.contains("ফল") || q.contains("পানি") || q.contains("আয়রন") || q.contains("food") || q.contains("diet")) {
            return """রক্তদানের পর শরীর দ্রুত পুনরুদ্ধারের জন্য করণীয় খাদ্যতালিকা:

১. পর্যাপ্ত তরল পানীয়:
   - অন্তত ৩ থেকে ৪ গ্লাস বিশুদ্ধ পানি, ডাবের পানি, ওরাল স্যালাইন বা তাজা ফলের রস পান করুন।

২. আয়রনসমৃদ্ধ খাবার:
   - লাল শাক, কচু শাক, পালং শাক, মসুর ডাল, ডিমের কুসুম, কলিজা ও চর্বিহীন মাংস।

৩. ভিটামিন-সি যুক্ত ফল:
   - লেবু, আমলকী, পেয়ারা, কমলা বা মাল্টা উদ্ভিজ্জ খাবার থেকে আয়রন শোষণে সাহায্য করে।

৪. সতর্কতা:
   - মূল খাবারের পরপরই চা বা কফি পান করা এড়িয়ে চলুন, কারণ এটি আয়রন শোষণে বাধা দেয়।"""
        }

        if (q.contains("দুর্বল") || q.contains("মাথা ঘোরে") || q.contains("মাথা ঘোরা") || q.contains("ক্লান্ত") || q.contains("বমি") || q.contains("অসুস্থ") || q.contains("weak") || q.contains("dizzy")) {
            return """রক্তদানের পর সাময়িক মাথা ঘোরা বা হালকা দুর্বলতা হলে করণীয়:

১. অবিলম্বে বসে বা শুয়ে পড়ুন এবং পা দুটি কিছুটা উঁচুতে রাখুন।
২. গ্লুকোজ পানি, ওরাল স্যালাইন বা ফলের জুস ধীরে ধীরে পান করুন।
৩. চোখে-মুখে ঠাণ্ডা পানির ঝাপটা দিন এবং অন্তত ১৫–২০ মিনিট বিশ্রাম নিন।

সতর্কতা: ১ ঘণ্টার বেশি সময় মাথা ঘোরা, বুকে ব্যথা বা তীব্র শ্বাসকষ্ট থাকলে দ্রুত নিকটস্থ চিকিৎসকের শরণাপন্ন হোন।"""
        }

        if (q.contains("বিশ্রাম") || q.contains("ব্যায়াম") || q.contains("কাজ") || q.contains("ভারী") || q.contains("gym") || q.contains("rest")) {
            return """রক্তদানের পর বিশ্রাম ও দৈনন্দিন কাজের নিয়ম:

১. রক্তদান শেষেই অন্তত ১৫–২০ মিনিট পর্যবেক্ষণে বিশ্রাম নিন।
২. পরবর্তী ২৪ ঘণ্টা ভারী ওজন তোলা, জিম বা অতিরিক্ত শারীরিক পরিশ্রম এড়িয়ে চলুন।
৩. রাতে ৭–৮ ঘণ্টা পর্যাপ্ত ঘুম নিশ্চিত করুন।
৪. ব্যান্ডেজ বা তুলা অন্তত ৪–৫ ঘণ্টা রাখুন।"""
        }

        if (q.contains("কতদিন") || q.contains("কবে") || q.contains("সময়") || q.contains("মাস") || q.contains("কত দিন") || q.contains("interval") || q.contains("frequency")) {
            return """রক্তদানের নিরাপদ বিরতি:

• পুরুষ রক্তদাতা: প্রতি ৩ মাস (৯০ দিন) পর পর।
• নারী রক্তদাতা: প্রতি ৪ মাস (১২০ দিন) পর পর।
• প্লেটলেট দান: চিকিৎসকের পরামর্শে প্রতি ১৫ দিন পর পর।"""
        }

        if (q.contains("কে রক্ত") || q.contains("যোগ্যতা") || q.contains("ওজন") || q.contains("বয়স") || q.contains("নিয়ম") || q.contains("eligib")) {
            return """রক্তদানের প্রাথমিক যোগ্যতা:

১. বয়স: ১৮ থেকে ৬০ বছর।
২. ওজন: পুরুষ অন্তত ৫০ কেজি, নারী অন্তত ৪৫ কেজি।
৩. হিমোগ্লোবিন: অন্তত ১২.৫ গ্রাম/ডেসিলিটার।
৪. সংক্রমণমুক্ত অবস্থা: জ্বর, সর্দি বা অ্যান্টিবায়োটিক চলাকালীন রক্তদান করা যাবে না।"""
        }

        if (q.contains("গ্রুপ") || q.contains("পজিটিভ") || q.contains("নেগেটিভ") || q.contains("ম্যাচিং") || q.contains("blood group")) {
            return """রক্তের গ্রুপ ম্যাচিং নির্দেশিকা:

• O- (নেগেটিভ): সার্বজনীন দাতা — সকল গ্রুপের রোগীকে দিতে পারেন।
• AB+ (পজিটিভ): সার্বজনীন গ্রহীতা — সকল গ্রুপের কাছ থেকে নিতে পারেন।
• পজিটিভ গ্রুপের রোগী (+ বা - উভয় থেকেই রক্ত নিতে পারেন, মূল গ্রুপ ম্যাচ সাপেক্ষে); নেগেটিভ গ্রুপের রোগী কেবল নেগেটিভ গ্রুপ থেকেই রক্ত নিতে পারেন।"""
        }

        if (q.contains("জরুরি") || q.contains("রক্ত চাই") || q.contains("রক্ত লাগবে") || q.contains("রোগী") || q.contains("urgent")) {
            return """জরুরি রক্তের প্রয়োজন হলে:

১. নিচের নেভিগেশন বারের 'রক্তের আবেদন' ট্যাবে যান।
২. রোগীর রক্তের গ্রুপ, ব্যাগ সংখ্যা, হাসপাতাল ও হোয়াটসঅ্যাপ নম্বর পূরণ করুন।
৩. আবেদন জমা দিলে ৩০ কিলোমিটারের মধ্যে থাকা উপযুক্ত সক্রিয় রক্তদাতাদের কাছে সতর্কবার্তা পৌঁছাবে।"""
        }

        return """রক্তদান স্বাস্থ্য নির্দেশিকা — মূল ৪টি নিয়ম:

১. রক্তদানের আগে ও পরে পর্যাপ্ত বিশুদ্ধ পানি বা স্যালাইন পান করুন।
২. শাকসবজি, ডাল, ডিম ও ভিটামিন-সি যুক্ত ফল খান।
৩. রক্তদানের দিন ভারী পরিশ্রম এড়িয়ে পর্যাপ্ত বিশ্রাম নিন।
৪. কোনো অস্বাভাবিক উপসর্গ দেখা দিলে অবশ্যই নিকটস্থ চিকিৎসকের পরামর্শ নিন।"""
    }
}
