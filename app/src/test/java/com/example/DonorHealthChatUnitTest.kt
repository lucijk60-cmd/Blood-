package com.example

import com.example.gemini.DonorHealthChatService
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The curated offline guide is the fallback when the Cloud Function proxy is
 * unreachable, so each major topic must still return specific advice.
 */
class DonorHealthChatUnitTest {

    @Test
    fun greetingGuideWelcomesUser() {
        val reply = DonorHealthChatService.getOfflineDonationGuide("হ্যালো")
        assertTrue(reply.contains("স্বাগতম"))
    }

    @Test
    fun foodGuideMentionsIronAndWater() {
        val reply = DonorHealthChatService.getOfflineDonationGuide("রক্তদানের পর কী খাব?")
        assertTrue(reply.contains("পানি"))
        assertTrue(reply.contains("আয়রন"))
    }

    @Test
    fun dizzinessGuideWarnsAboutDoctorVisit() {
        val reply = DonorHealthChatService.getOfflineDonationGuide("মাথা ঘোরা")
        assertTrue(reply.contains("চিকিৎসক"))
    }

    @Test
    fun intervalGuideMentionsSafeGap() {
        val reply = DonorHealthChatService.getOfflineDonationGuide("কতদিন পর পর রক্ত দেওয়া যায়?")
        assertTrue(reply.contains("৯০"))
    }

    @Test
    fun emergencyGuidePointsToRequestTab() {
        val reply = DonorHealthChatService.getOfflineDonationGuide("জরুরি রক্ত লাগবে")
        assertTrue(reply.contains("রক্তের আবেদন"))
    }

    @Test
    fun unknownQuestionStillReturnsSafetyAdvice() {
        val reply = DonorHealthChatService.getOfflineDonationGuide("xyzzy")
        assertTrue(reply.contains("চিকিৎসক"))
        assertFalse(reply.isBlank())
    }
}
