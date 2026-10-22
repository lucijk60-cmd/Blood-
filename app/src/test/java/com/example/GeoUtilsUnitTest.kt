package com.example

import com.example.util.GeoUtils
import com.example.util.WhatsAppHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoUtilsUnitTest {

    @Test
    fun haversineDistance_within30Km_returnsTrue() {
        // Dhaka Farmgate: 23.7570, 90.3890
        // Dhaka Uttara (~14 km): 23.8759, 90.3795
        val farmgateLat = 23.7570
        val farmgateLon = 90.3890
        val uttaraLat = 23.8759
        val uttaraLon = 90.3795

        val distance = GeoUtils.calculateDistanceKm(farmgateLat, farmgateLon, uttaraLat, uttaraLon)
        assertTrue("Distance should be under 30km", distance < GeoUtils.ALERT_RADIUS_KM)
        assertTrue("Distance should be approximately 13-15km", distance in 12.0..16.0)
    }

    @Test
    fun haversineDistance_outside30Km_returnsFalse() {
        // Dhaka: 23.8103, 90.4125
        // Sylhet (~200 km): 24.8949, 91.8687
        val dhakaLat = 23.8103
        val dhakaLon = 90.4125
        val sylhetLat = 24.8949
        val sylhetLon = 91.8687

        val distance = GeoUtils.calculateDistanceKm(dhakaLat, dhakaLon, sylhetLat, sylhetLon)
        assertTrue("Distance should be well over 30km", distance > GeoUtils.ALERT_RADIUS_KM)
    }

    @Test
    fun bloodCompatibility_allTransfusionRules() {
        // Universal donor O-
        val allGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")
        for (g in allGroups) {
            assertTrue("O- must be compatible with $g", GeoUtils.isBloodCompatible("O-", g))
        }

        // O+
        assertTrue(GeoUtils.isBloodCompatible("O+", "O+"))
        assertTrue(GeoUtils.isBloodCompatible("O+", "A+"))
        assertTrue(GeoUtils.isBloodCompatible("O+", "B+"))
        assertTrue(GeoUtils.isBloodCompatible("O+", "AB+"))
        assertFalse(GeoUtils.isBloodCompatible("O+", "O-"))
        assertFalse(GeoUtils.isBloodCompatible("O+", "A-"))
        assertFalse(GeoUtils.isBloodCompatible("O+", "B-"))
        assertFalse(GeoUtils.isBloodCompatible("O+", "AB-"))

        // AB+ universal recipient
        for (g in allGroups) {
            assertTrue("Every donor should be compatible with AB+ patient (donor: $g)", GeoUtils.isBloodCompatible(g, "AB+"))
        }

        // AB-
        assertTrue(GeoUtils.isBloodCompatible("AB-", "AB-"))
        assertTrue(GeoUtils.isBloodCompatible("AB-", "AB+"))
        assertFalse(GeoUtils.isBloodCompatible("AB-", "A+"))
        assertFalse(GeoUtils.isBloodCompatible("AB-", "O-"))
    }

    @Test
    fun toBengaliNumber_correctConversion() {
        assertEquals("০", GeoUtils.toBengaliNumber(0))
        assertEquals("১", GeoUtils.toBengaliNumber(1))
        assertEquals("১২৩৪৫৬৭৮৯০", GeoUtils.toBengaliNumber("1234567890"))
        assertEquals("৫.২ কিমি", GeoUtils.formatDistanceBengali(5.2))
    }

    @Test
    fun whatsAppHelper_cleanPhoneNumber_normalizesCorrectly() {
        assertEquals("8801711223344", WhatsAppHelper.cleanPhoneNumber("01711223344"))
        assertEquals("8801711223344", WhatsAppHelper.cleanPhoneNumber("+8801711223344"))
        assertEquals("8801711223344", WhatsAppHelper.cleanPhoneNumber("8801711223344"))
        assertEquals("8801711223344", WhatsAppHelper.cleanPhoneNumber("01711-223344"))
    }

    @Test
    fun coordinateValidation_rejectsNullIslandAndInvalidValues() {
        assertFalse(com.example.service.BloodAlertForegroundService.isValidCoordinate(null, 90.0))
        assertFalse(com.example.service.BloodAlertForegroundService.isValidCoordinate(23.0, null))
        assertFalse(com.example.service.BloodAlertForegroundService.isValidCoordinate(0.0, 0.0)) // Null Island
        assertFalse(com.example.service.BloodAlertForegroundService.isValidCoordinate(95.0, 50.0)) // Lat > 90
        assertFalse(com.example.service.BloodAlertForegroundService.isValidCoordinate(23.0, 200.0)) // Lon > 180
        assertFalse(com.example.service.BloodAlertForegroundService.isValidCoordinate(Double.NaN, 90.0))

        assertTrue(com.example.service.BloodAlertForegroundService.isValidCoordinate(23.8103, 90.4125))
        assertTrue(com.example.service.BloodAlertForegroundService.isValidCoordinate(22.3569, 91.7832))
    }
}
