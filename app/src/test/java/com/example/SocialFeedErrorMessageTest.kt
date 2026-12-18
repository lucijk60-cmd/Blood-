package com.example

import com.example.ui.social.socialFeedErrorMessage
import com.example.ui.social.socialPostTimeLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SocialFeedErrorMessageTest {
    @Test
    fun permissionDeniedPointsToFirestoreRulesAndSignIn() {
        val message = socialFeedErrorMessage("backend details", "PERMISSION_DENIED")
        assertTrue(message.contains("Firestore rules"))
        assertTrue(message.contains("সাইন ইন"))
    }

    @Test
    fun unavailableSuggestsNetworkAndRetry() {
        val message = socialFeedErrorMessage("backend details", "UNAVAILABLE")
        assertTrue(message.contains("ইন্টারনেট"))
    }

    @Test
    fun timeoutDoesNotLeaveUserWaitingIndefinitely() {
        val message = socialFeedErrorMessage("timed out", "TIMEOUT")
        assertTrue(message.contains("দেরি"))
        assertTrue(message.contains("আবার চেষ্টা"))
    }

    @Test
    fun malformedLegacyDataHasSeparateGuidance() {
        val message = socialFeedErrorMessage("bad document", "DATA_FORMAT")
        assertTrue(message.contains("পুরনো পোস্ট"))
    }

    @Test
    fun unknownErrorsDoNotExposeBackendDetails() {
        val message = socialFeedErrorMessage("sensitive or technical backend detail", "UNKNOWN")
        assertTrue(message.contains("Firebase"))
        assertTrue(!message.contains("sensitive or technical backend detail"))
    }

    @Test
    fun postTimeUsesBengaliRelativeLabelsAndDoesNotInventMissingTimes() {
        val now = 1_000_000L
        assertEquals("সময় উল্লেখ নেই", socialPostTimeLabel(null, now))
        assertEquals("এইমাত্র", socialPostTimeLabel(now + 60_000L, now))
        assertEquals("২ মিনিট আগে", socialPostTimeLabel(now - 120_000L, now))
        assertEquals("১ ঘণ্টা আগে", socialPostTimeLabel(now - 3_600_000L, now))
    }
}
