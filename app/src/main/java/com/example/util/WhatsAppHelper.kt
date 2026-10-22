package com.example.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import java.net.URLEncoder

object WhatsAppHelper {

    /**
     * Normalizes Bangladesh or international phone number for WhatsApp URL.
     * E.g. "01711223344" -> "8801711223344"
     * "+8801711223344" -> "8801711223344"
     */
    fun cleanPhoneNumber(raw: String): String {
        val digitsOnly = raw.filter { it.isDigit() }
        return when {
            digitsOnly.startsWith("880") -> digitsOnly
            digitsOnly.startsWith("0") -> "88$digitsOnly"
            else -> digitsOnly
        }
    }

    /**
     * Builds and launches WhatsApp chat with prefilled Bengali message.
     */
    fun openWhatsAppChat(
        context: Context,
        rawNumber: String,
        patientName: String,
        bloodGroup: String,
        bagsCount: Long
    ) {
        val cleaned = cleanPhoneNumber(rawNumber)
        if (cleaned.length < 8) {
            Toast.makeText(context, "ফোন নম্বরটি সঠিক নয়।", Toast.LENGTH_SHORT).show()
            return
        }

        val bagsStr = GeoUtils.toBengaliNumber(bagsCount)
        val message = "আসসালামু আলাইকুম, আমি 'Blood Donor Alert' অ্যাপে ${patientName}-এর জন্য $bloodGroup রক্তের $bagsStr ব্যাগ জরুরি আবেদন দেখেছি। আমি রক্তদানে সহায়তা করতে যোগাযোগ করছি।"

        val encodedMessage = try {
            URLEncoder.encode(message, "UTF-8")
        } catch (_: Exception) {
            ""
        }

        val waUri = Uri.parse("https://api.whatsapp.com/send?phone=$cleaned&text=$encodedMessage")

        val intent = Intent(Intent.ACTION_VIEW, waUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val pm = context.packageManager
        val isStandardWaInstalled = isPackageInstalled("com.whatsapp", pm)
        val isBusinessWaInstalled = isPackageInstalled("com.whatsapp.w4b", pm)

        when {
            isStandardWaInstalled -> intent.setPackage("com.whatsapp")
            isBusinessWaInstalled -> intent.setPackage("com.whatsapp.w4b")
        }

        try {
            context.startActivity(intent)
        } catch (e: Exception) {
            // Fallback to browser or default URI intent
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleaned?text=$encodedMessage")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (fallbackError: Exception) {
                Toast.makeText(
                    context,
                    "হোয়াটসঅ্যাপ ওপেন করা সম্ভব হয়নি। সরাসরি ফোন কল করুন।",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun isPackageInstalled(packageName: String, packageManager: PackageManager): Boolean {
        return try {
            packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: Exception) {
            false
        }
    }
}
