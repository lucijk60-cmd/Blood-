package com.example

import com.example.ui.social.socialFeedErrorMessage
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
    fun unknownErrorsDoNotExposeBackendDetails() {
        val message = socialFeedErrorMessage("sensitive or technical backend detail", "UNKNOWN")
        assertTrue(message.contains("Firebase"))
        assertTrue(!message.contains("sensitive or technical backend detail"))
    }
}
