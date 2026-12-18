package com.example.gemini

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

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

/**
 * Donor health chat.
 *
 * Live AI answers are requested through the Cloud Function `donorHealthAdvice`
 * (europe-west1). The Gemini API key is never shipped inside the APK; the
 * function validates the signed-in user, applies App Check, rate limits and
 * input validation, and falls back to the curated offline guide on failure.
 */
object DonorHealthChatService {
    private const val TAG = "DonorHealthChat"
    private const val FUNCTIONS_REGION = "europe-west1"
    private const val FUNCTION_NAME = "donorHealthAdvice"
    private const val MAX_MESSAGE_CHARS = 1000
    private const val MAX_HISTORY_ITEMS = 8
    private const val MAX_HISTORY_CHARS = 2000

    private val functions: FirebaseFunctions by lazy {
        FirebaseFunctions.getInstance(FUNCTIONS_REGION)
    }

    /** Live AI is available whenever the user is signed in (server-side proxy). */
    fun hasConfiguredApiKey(): Boolean {
        return FirebaseAuth.getInstance().currentUser != null
    }

    suspend fun sendMessage(
        history: List<ChatMessage>,
        newMessage: String
    ): Result<HealthAdviceResponse> {
        val question = newMessage.trim()
        if (question.isEmpty()) {
            return Result.failure(IllegalArgumentException("অনুগ্রহ করে একটি প্রশ্ন লিখুন।"))
        }
        if (FirebaseAuth.getInstance().currentUser == null) {
            return Result.success(
                offline(
                    question,
                    "লাইভ এআই ব্যবহারের জন্য সাইন ইন করুন। নিচে অফলাইন রক্তদান নির্দেশিকা দেখানো হলো।"
                )
            )
        }

        val payload = hashMapOf<String, Any>(
            "message" to question.take(MAX_MESSAGE_CHARS),
            "history" to history.takeLast(MAX_HISTORY_ITEMS).map { msg ->
                hashMapOf(
                    "role" to if (msg.sender == MessageSender.USER) "user" else "model",
                    "text" to msg.text.take(MAX_HISTORY_CHARS)
                )
            }
        )

        return try {
            val result = functions.getHttpsCallable(FUNCTION_NAME).call(payload).await()
            val text = (result.data as? Map<*, *>)?.get("text") as? String
            if (!text.isNullOrBlank()) {
                Result.success(HealthAdviceResponse(text = text.trim(), isLiveAi = true))
            } else {
                Result.success(offline(question, "লাইভ এআই উত্তর পাওয়া যায়নি। নিচে অফলাইন রক্তদান নির্দেশিকা দেখানো হলো।"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            Log.w(TAG, "donorHealthAdvice failed: ${e.code}")
            val note = when (e.code) {
                FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED ->
                    "একটু আগে অনেক প্রশ্ন করা হয়েছে। অনুগ্রহ করে কিছুক্ষণ অপেক্ষা করে আবার চেষ্টা করুন। নিচে অফলাইন নির্দেশিকা দেখানো হলো।"
                FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                    "সেশন মেয়াদোত্তীর্ণ হয়েছে। অনুগ্রহ করে আবার সাইন ইন করুন। নিচে অফলাইন নির্দেশিকা দেখানো হলো।"
                FirebaseFunctionsException.Code.FAILED_PRECONDITION ->
                    "লাইভ এআই সেবা এখনো কনফিগার করা হয়নি। নিচে অফলাইন রক্তদান নির্দেশিকা দেখানো হলো।"
                else ->
                    "লাইভ এআই সার্ভিসে সাময়িক সংযোগ পাওয়া যায়নি। নিচে অফলাইন রক্তদান নির্দেশিকা দেখানো হলো।"
            }
            Result.success(offline(question, note))
        } catch (e: Exception) {
            Log.w(TAG, "donorHealthAdvice request failed: ${e.javaClass.simpleName}")
            Result.success(offline(question, "ইন্টারনেট সংযোগ পুনরায় পরীক্ষা করে আবার চেষ্টা করুন। নিচে অফলাইন রক্তদান নির্দেশিকা দেখানো হলো।"))
        }
    }

    private fun offline(query: String, note: String) = HealthAdviceResponse(
        text = getOfflineDonationGuide(query),
        isLiveAi = false,
        statusNote = note
    )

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
