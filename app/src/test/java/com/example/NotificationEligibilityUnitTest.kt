package com.example

import com.example.data.model.AdminUser
import com.example.data.model.AppUpdateConfig
import com.example.data.model.BloodRequest
import com.example.data.model.HomeBannerConfig
import com.example.data.model.SocialPost
import com.example.gemini.DonorHealthChatService
import com.example.util.NotificationEligibility
import com.example.util.SafeUrlValidator
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class NotificationEligibilityUnitTest {

    private fun sampleRequest(
        requestId: String = "req-1",
        userId: String = "other-user",
        bloodGroup: String = "AB+",
        lat: Double? = 23.7570,
        lon: Double? = 90.3890,
        status: String = "ACTIVE",
        ageMillis: Long = 60_000L,
        nowMillis: Long = 1_700_000_000_000L
    ): BloodRequest {
        return BloodRequest(
            requestId = requestId,
            userId = userId,
            patientName = "রোগী",
            bloodGroup = bloodGroup,
            bagsCount = 1L,
            whatsappNumber = "01711223344",
            latitude = lat,
            longitude = lon,
            status = status,
            createdAt = Timestamp(Date(nowMillis - ageMillis))
        )
    }

    @Test
    fun eligibility_allowsCompatibleNearbyActiveDonor() {
        val now = 1_700_000_000_000L
        val req = sampleRequest(bloodGroup = "AB+", lat = 23.8759, lon = 90.3795, nowMillis = now)
        val result = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = "donor@example.com",
            donorBloodGroup = "O+",
            isAvailableDonor = true,
            notificationsEnabled = true,
            donorLat = 23.7570,
            donorLon = 90.3890,
            request = req,
            nowMillis = now
        )
        assertTrue(result.shouldAlert)
        assertNotNull(result.distanceKm)
        assertTrue((result.distanceKm ?: 99.0) < 30.0)
    }

    @Test
    fun eligibility_blocksWhenDonorUnavailableOrNotificationsDisabled() {
        val now = 1_700_000_000_000L
        val req = sampleRequest(nowMillis = now)

        val unavailable = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = null,
            donorBloodGroup = "O-",
            isAvailableDonor = false,
            notificationsEnabled = true,
            donorLat = 23.7570,
            donorLon = 90.3890,
            request = req,
            nowMillis = now
        )
        assertFalse(unavailable.shouldAlert)
        assertEquals("donor_unavailable", unavailable.reason)

        val muted = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = null,
            donorBloodGroup = "O-",
            isAvailableDonor = true,
            notificationsEnabled = false,
            donorLat = 23.7570,
            donorLon = 90.3890,
            request = req,
            nowMillis = now
        )
        assertFalse(muted.shouldAlert)
        assertEquals("notifications_disabled", muted.reason)
    }

    @Test
    fun eligibility_blocksOwnRequestsAndIncompatibleAndDistantAndStale() {
        val now = 1_700_000_000_000L

        val own = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = "donor@example.com",
            donorBloodGroup = "O-",
            isAvailableDonor = true,
            notificationsEnabled = true,
            donorLat = 23.7570,
            donorLon = 90.3890,
            request = sampleRequest(userId = "donor-1", nowMillis = now),
            nowMillis = now
        )
        assertFalse(own.shouldAlert)
        assertEquals("own_request", own.reason)

        val incompatible = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = null,
            donorBloodGroup = "AB+",
            isAvailableDonor = true,
            notificationsEnabled = true,
            donorLat = 23.7570,
            donorLon = 90.3890,
            request = sampleRequest(bloodGroup = "O-", nowMillis = now),
            nowMillis = now
        )
        assertFalse(incompatible.shouldAlert)
        assertEquals("blood_group_incompatible", incompatible.reason)

        val distant = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = null,
            donorBloodGroup = "O-",
            isAvailableDonor = true,
            notificationsEnabled = true,
            donorLat = 23.8103,
            donorLon = 90.4125,
            request = sampleRequest(lat = 24.8949, lon = 91.8687, nowMillis = now),
            nowMillis = now
        )
        assertFalse(distant.shouldAlert)
        assertEquals("outside_30km_radius", distant.reason)

        val stale = NotificationEligibility.shouldTriggerEmergencyAlert(
            currentUserId = "donor-1",
            currentUserEmail = null,
            donorBloodGroup = "O-",
            isAvailableDonor = true,
            notificationsEnabled = true,
            donorLat = 23.7570,
            donorLon = 90.3890,
            request = sampleRequest(ageMillis = 45 * 60 * 1000L, nowMillis = now),
            nowMillis = now
        )
        assertFalse(stale.shouldAlert)
        assertEquals("stale_request", stale.reason)
    }

    @Test
    fun safeUrlValidator_blocksUnsafeSchemesAndInvalidPhones() {
        assertFalse(SafeUrlValidator.isValidHttpUrl("javascript:alert(1)", allowBlank = false))
        assertFalse(SafeUrlValidator.isValidHttpUrl("file:///etc/passwd", allowBlank = false))
        assertFalse(SafeUrlValidator.isValidHttpUrl("intent://scan/#Intent;end", allowBlank = false))
        assertFalse(SafeUrlValidator.isValidHttpUrl("   ", allowBlank = false))
        assertTrue(SafeUrlValidator.isValidHttpUrl("", allowBlank = true))
        assertTrue(SafeUrlValidator.isValidHttpUrl("https://github.com/lucijk60-cmd/Blood-/releases/latest"))

        assertTrue(SafeUrlValidator.isValidPhoneNumber("01711223344"))
        assertTrue(SafeUrlValidator.isValidPhoneNumber("+8801812345678"))
        assertFalse(SafeUrlValidator.isValidPhoneNumber("017112233"))
        assertFalse(SafeUrlValidator.isValidPhoneNumber("12345"))
    }

    @Test
    fun homeBannerAdminSocialPostAndUpdateConfig_workAsExpected() {
        val bannerMap = HomeBannerConfig(
            imageUrl = "https://example.com/banner.jpg",
            title = "জরুরি রক্তদান",
            subtitle = "জীবন বাঁচান",
            isVisible = true
        ).toMap()
        assertEquals("https://example.com/banner.jpg", bannerMap["imageUrl"])
        assertEquals(true, bannerMap["isVisible"])

        val socialMap = SocialPost(
            postId = "post-1",
            userId = "user-1",
            authorName = "রাশেদ",
            caption = "আজ রক্তদান করেছি।",
            imageUrl = "",
            likeCount = -5L
        ).toMap()
        assertEquals("post-1", socialMap["postId"])
        assertNull(socialMap["imageUrl"])
        assertEquals(0L, socialMap["likeCount"])

        val updateCfg = AppUpdateConfig()
        assertEquals(15L, updateCfg.latestVersionCode)
        assertEquals("1.14", updateCfg.latestVersionName)

        assertTrue(AdminUser.isSuperAdmin("JABEDBSJB5.SS@GMAIL.COM"))
        assertFalse(AdminUser.isSuperAdmin("user@example.com"))

        val guide = DonorHealthChatService.getOfflineDonationGuide("রক্তদানের কতদিন পর আবার দেওয়া যায়?")
        assertTrue(guide.isNotBlank())
    }

    @Test
    fun safeUrlValidator_requiresHttpsForAppUpdateApkLinks() {
        assertTrue(SafeUrlValidator.isValidHttpsUrl("https://github.com/lucijk60-cmd/Blood-/releases/latest/download/app-release.apk"))
        assertFalse(SafeUrlValidator.isValidHttpsUrl("http://example.com/app.apk"))
        assertFalse(SafeUrlValidator.isValidHttpsUrl("javascript:alert(1)"))
        assertFalse(SafeUrlValidator.isValidHttpsUrl(""))
        assertTrue(SafeUrlValidator.isValidHttpsUrl("", allowBlank = true))
    }
}
