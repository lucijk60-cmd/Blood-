package com.example

import com.example.data.model.BloodRequest
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BloodRequestUnitTest {

    @Test
    fun bloodRequest_toMap_serializesEssentialFieldsCorrectly() {
        val request = BloodRequest(
            id = "doc123",
            requestId = "req-abc-1",
            userId = "user_456",
            patientName = "কামাল হোসেন",
            bloodGroup = "B+",
            bagsCount = 2L,
            reason = "জরুরি সার্জারি",
            whatsappNumber = "01700112233",
            latitude = 23.8103,
            longitude = 90.4125,
            locationName = "ঢাকা মেডিকেল কলেজ হাসপাতাল",
            status = "ACTIVE"
        )

        val map = request.toMap()
        assertEquals("req-abc-1", map["requestId"])
        assertEquals("user_456", map["userId"])
        assertEquals("কামাল হোসেন", map["patientName"])
        assertEquals("B+", map["bloodGroup"])
        assertEquals(2L, map["bagsCount"])
        assertEquals("জরুরি সার্জারি", map["reason"])
        assertEquals("01700112233", map["whatsappNumber"])
        assertEquals(23.8103, map["latitude"])
        assertEquals(90.4125, map["longitude"])
        assertEquals("ঢাকা মেডিকেল কলেজ হাসপাতাল", map["locationName"])
        assertEquals("ACTIVE", map["status"])
    }

    @Test
    fun bloodRequest_toMap_omitsBlankOptionalFields() {
        val request = BloodRequest(
            requestId = "req-min-2",
            userId = "user_789",
            patientName = "রহিম",
            bloodGroup = "O+",
            bagsCount = 1L,
            reason = "   ",
            whatsappNumber = "01811223344",
            latitude = null,
            longitude = null,
            locationName = "",
            status = "ACTIVE"
        )

        val map = request.toMap()
        assertNull(map["reason"])
        assertNull(map["latitude"])
        assertNull(map["longitude"])
        assertNull(map["locationName"])
        assertEquals("ACTIVE", map["status"])
    }

    @Test
    fun userProfile_toMap_serializesCorrectly() {
        val profile = UserProfile(
            userId = "user_100",
            name = "তানভীর আহমেদ",
            bloodGroup = "AB+",
            phone = "01999887766",
            isAvailableDonor = true,
            latitude = 23.7500,
            longitude = 90.3900,
            hasLocation = true,
            locationName = "ধানমন্ডি, ঢাকা",
            notificationsEnabled = true
        )

        val map = profile.toMap()
        assertEquals("user_100", map["userId"])
        assertEquals("তানভীর আহমেদ", map["name"])
        assertEquals("AB+", map["bloodGroup"])
        assertEquals(true, map["isAvailableDonor"])
        assertEquals(true, map["hasLocation"])
        assertEquals(true, map["notificationsEnabled"])
        assertEquals(23.7500, map["latitude"])
        assertEquals("ধানমন্ডি, ঢাকা", map["locationName"])
    }
}
