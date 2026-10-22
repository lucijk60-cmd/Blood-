package com.example.ui.alert

import android.app.Activity
import android.os.Bundle
import com.example.util.WhatsAppHelper

/**
 * Transparent trampoline activity that directly opens WhatsApp from a notification action click.
 * Guaranteed to comply with Android 10-14 background activity start restrictions.
 */
class WhatsAppTrampolineActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val rawPhone = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        val patientName = intent.getStringExtra(EXTRA_PATIENT).orEmpty().ifBlank { "রোগী" }
        val bloodGroup = intent.getStringExtra(EXTRA_GROUP).orEmpty()
        val bagsCount = intent.getLongExtra(EXTRA_BAGS, 1L)

        if (rawPhone.isNotBlank()) {
            WhatsAppHelper.openWhatsAppChat(
                context = this,
                rawNumber = rawPhone,
                patientName = patientName,
                bloodGroup = bloodGroup,
                bagsCount = bagsCount
            )
        }

        finish()
    }

    companion object {
        const val EXTRA_PHONE = "EXTRA_PHONE"
        const val EXTRA_PATIENT = "EXTRA_PATIENT"
        const val EXTRA_GROUP = "EXTRA_GROUP"
        const val EXTRA_BAGS = "EXTRA_BAGS"
    }
}
