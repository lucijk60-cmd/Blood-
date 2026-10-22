package com.example.util

import android.content.Context
import android.content.Intent
import android.location.Address
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object GeoUtils {
    private const val TAG = "GeoUtils"
    private const val EARTH_RADIUS_KM = 6371.0
    const val ALERT_RADIUS_KM = 30.0

    /**
     * Haversine formula to calculate great-circle distance between two GPS coordinates in kilometers.
     */
    fun calculateDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(rLat1) * cos(rLat2) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return EARTH_RADIUS_KM * c
    }

    /**
     * Checks if GPS / Location services are enabled on the device.
     */
    fun isLocationServiceEnabled(context: Context): Boolean {
        return try {
            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                    locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Checks clinical blood compatibility for transfusion:
     * - O- can donate to everyone
     * - O+ can donate to O+, A+, B+, AB+
     * - A- can donate to A-, A+, AB-, AB+
     * - A+ can donate to A+, AB+
     * - B- can donate to B-, B+, AB-, AB+
     * - B+ can donate to B+, AB+
     * - AB- can donate to AB-, AB+
     * - AB+ can only donate to AB+
     */
    fun isBloodCompatible(donorGroup: String, patientGroup: String): Boolean {
        val d = donorGroup.trim().uppercase()
        val p = patientGroup.trim().uppercase()

        if (d == p) return true

        return when (d) {
            "O-" -> true
            "O+" -> p in listOf("O+", "A+", "B+", "AB+")
            "A-" -> p in listOf("A-", "A+", "AB-", "AB+")
            "A+" -> p in listOf("A+", "AB+")
            "B-" -> p in listOf("B-", "B+", "AB-", "AB+")
            "B+" -> p in listOf("B+", "AB+")
            "AB-" -> p in listOf("AB-", "AB+")
            "AB+" -> p == "AB+"
            else -> false
        }
    }

    /**
     * Convert English digits to Bengali digits.
     */
    fun toBengaliNumber(number: Any): String {
        val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val str = number.toString()
        val sb = StringBuilder()
        for (ch in str) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /**
     * Format distance in Bengali.
     * If distance is less than 1 km (e.g. 0.45 km), displays in meters: "৪৫০ মিটার".
     * If 1 km or more, displays in km: "২.৩ কিমি".
     */
    fun formatDistanceBengali(km: Double): String {
        return if (km < 1.0) {
            val meters = (km * 1000).toInt().coerceAtLeast(10)
            "${toBengaliNumber(meters)} মিটার"
        } else {
            val rounded = String.format(Locale.US, "%.1f", km)
            "${toBengaliNumber(rounded)} কিমি"
        }
    }

    /**
     * Formats GPS accuracy in meters to Bengali (e.g. "±৮ মি.").
     */
    fun formatAccuracyBengali(accuracyMeters: Float?): String {
        if (accuracyMeters == null || accuracyMeters <= 0f) return "সক্রিয়"
        val rounded = accuracyMeters.toInt()
        return "±${toBengaliNumber(rounded)} মি."
    }

    /**
     * Reverse geocodes GPS coordinates into human-readable area / hospital / address name.
     * Uses Android's Geocoder on IO dispatcher with Bengali locale preferred.
     */
    suspend fun getAddressFromCoordinates(
        context: Context,
        latitude: Double,
        longitude: Double
    ): String? = withContext(Dispatchers.IO) {
        if (!Geocoder.isPresent()) return@withContext null

        try {
            val geocoder = Geocoder(context, Locale("bn", "BD"))

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCoroutine { cont ->
                    geocoder.getFromLocation(
                        latitude,
                        longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: MutableList<Address>) {
                                val addr = addresses.firstOrNull()
                                cont.resume(formatAddressSnippet(addr))
                            }

                            override fun onError(errorMessage: String?) {
                                Log.w(TAG, "Geocode error: $errorMessage")
                                cont.resume(null)
                            }
                        }
                    )
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(latitude, longitude, 1)
                formatAddressSnippet(addresses?.firstOrNull())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to reverse geocode: ${e.message}")
            null
        }
    }

    private fun formatAddressSnippet(address: Address?): String? {
        if (address == null) return null

        val parts = mutableListOf<String>()

        // Specific sub-locality (e.g. Dhanmondi, Mirpur, Gulshan)
        val subLocality = address.subLocality ?: address.featureName
        if (!subLocality.isNullOrBlank() && !subLocality.all { it.isDigit() }) {
            parts.add(subLocality)
        }

        // City/District (e.g. Dhaka, Chittagong, Sylhet)
        val locality = address.locality ?: address.subAdminArea ?: address.adminArea
        if (!locality.isNullOrBlank() && !parts.contains(locality)) {
            parts.add(locality)
        }

        return if (parts.isNotEmpty()) {
            parts.joinToString(", ")
        } else {
            address.getAddressLine(0)
        }
    }

    /**
     * Estimated travel / driving time in Bengali based on urban traffic conditions in Bangladesh.
     */
    fun getEstimatedTravelTimeBengali(distanceKm: Double): String {
        return when {
            distanceKm < 0.8 -> "পায়ে হেঁটে ৩-৫ মিনিট"
            distanceKm < 2.0 -> "যানবাহনে ৫-১০ মিনিট"
            distanceKm < 5.0 -> "যানবাহনে ১০-২০ মিনিট"
            distanceKm < 15.0 -> "যানবাহনে ২৫-৪৫ মিনিট"
            distanceKm < 30.0 -> "যানবাহনে ৪৫-৭০ মিনিট"
            else -> "দূরবর্তী এলাকা"
        }
    }

    /**
     * Opens Google Maps with turn-by-turn navigation or location pin to the given coordinates.
     */
    fun openGoogleMapsDirections(
        context: Context,
        lat: Double,
        lon: Double,
        label: String = "রক্তদান কেন্দ্র / রোগী"
    ) {
        try {
            // First try Google Maps navigation intent
            val gmmIntentUri = Uri.parse("google.navigation:q=$lat,$lon&mode=d")
            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
                setPackage("com.google.android.apps.maps")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            try {
                // Second try geo: URI
                val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon(${Uri.encode(label)})")
                val fallbackIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(fallbackIntent)
            } catch (_: Exception) {
                // Final fallback: Google Maps web URL
                val webUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lon")
                val webIntent = Intent(Intent.ACTION_VIEW, webUri).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(webIntent)
            }
        }
    }

    /**
     * Curated directory of major tertiary hospitals & medical colleges in Bangladesh
     * with high-accuracy GPS coordinates for quick 1-click selection.
     */
    val BANGLADESH_HOSPITALS = listOf(
        HospitalLocation("ঢাকা মেডিকেল কলেজ হাসপাতাল (DMCH)", "ঢাকা", "ঢাকা", 23.7260, 90.3976),
        HospitalLocation("বিএসএমএমইউ / পিজি হাসপাতাল, শাহবাগ", "ঢাকা", "ঢাকা", 23.7388, 90.3957),
        HospitalLocation("জাতীয় হৃদরোগ ইনস্টিটিউট (NICVD), শেরেবাংলা নগর", "ঢাকা", "ঢাকা", 23.7712, 90.3698),
        HospitalLocation("শহীদ সোহরাওয়ার্দী মেডিকেল কলেজ হাসপাতাল", "ঢাকা", "ঢাকা", 23.7699, 90.3708),
        HospitalLocation("জাতীয় অর্থোপেডিক (পঙ্গু হাসপাতাল - NITOR)", "ঢাকা", "ঢাকা", 23.7705, 90.3692),
        HospitalLocation("স্যার সলিমুল্লাহ মেডিকেল (মিটফোর্ড হাসপাতাল)", "ঢাকা", "ঢাকা", 23.7107, 90.4005),
        HospitalLocation("জাতীয় ক্যান্সার গবেষণা ইনস্টিটিউট, মহাখালী", "ঢাকা", "ঢাকা", 23.7788, 90.4005),
        HospitalLocation("কুর্মিটোলা জেনারেল হাসপাতাল, ঢাকা", "ঢাকা", "ঢাকা", 23.8242, 90.4125),
        HospitalLocation("বারডেম জেনারেল হাসপাতাল, শাহবাগ", "ঢাকা", "ঢাকা", 23.7381, 90.3951),
        HospitalLocation("এনাম মেডিকেল কলেজ হাসপাতাল, সাভার", "ঢাকা", "ঢাকা", 23.8510, 90.2588),
        HospitalLocation("চট্টগ্রাম মেডিকেল কলেজ হাসপাতাল (CMCH)", "চট্টগ্রাম", "চট্টগ্রাম", 22.3587, 91.8217),
        HospitalLocation("চট্টগ্রাম জেনারেল হাসপাতাল, আন্দরকিল্লা", "চট্টগ্রাম", "চট্টগ্রাম", 22.3385, 91.8365),
        HospitalLocation("রাজশাহী মেডিকেল কলেজ হাসপাতাল (RMCH)", "রাজশাহী", "রাজশাহী", 24.3707, 88.5833),
        HospitalLocation("সিলেট এম.এ.জি ওসমানী মেডিকেল কলেজ", "সিলেট", "সিলেট", 24.8988, 91.8519),
        HospitalLocation("খুলনা মেডিকেল কলেজ হাসপাতাল", "খুলনা", "খুলনা", 22.8286, 89.5398),
        HospitalLocation("শের-ই-বাংলা মেডিকেল কলেজ, বরিশাল", "বরিশাল", "বরিশাল", 22.6896, 90.3588),
        HospitalLocation("রংপুর মেডিকেল কলেজ হাসপাতাল", "রংপুর", "রংপুর", 25.7538, 89.2372),
        HospitalLocation("ময়মনসিংহ মেডিকেল কলেজ হাসপাতাল", "ময়মনসিংহ", "ময়মনসিংহ", 24.7471, 90.4103),
        HospitalLocation("কুমিল্লা মেডিকেল কলেজ হাসপাতাল", "চট্টগ্রাম", "কুমিল্লা", 23.4735, 91.1788),
        HospitalLocation("শহীদ জিয়াউর রহমান মেডিকেল, বগুড়া", "রাজশাহী", "বগুড়া", 24.8188, 89.3752),
        HospitalLocation("বঙ্গবন্ধু শেখ মুজিব মেডিকেল, ফরিদপুর", "ঢাকা", "ফরিদপুর", 23.6062, 89.8247)
    )
}

data class HospitalLocation(
    val name: String,
    val division: String,
    val district: String,
    val latitude: Double,
    val longitude: Double
)
