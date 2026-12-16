package com.example.ui.alert

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.data.model.BloodRequest
import com.example.ui.theme.MyApplicationTheme

class EmergencyAlertActivity : ComponentActivity() {

    private var currentRequest by mutableStateOf<BloodRequest?>(null)
    private var currentDistanceKm by mutableStateOf<Double?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        parseIntent(intent)

        setContent {
            MyApplicationTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x66000000))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .clickable { finish() },
                    contentAlignment = Alignment.Center
                ) {
                    currentRequest?.let { req ->
                        EmergencyAlertCard(
                            request = req,
                            distanceKm = currentDistanceKm,
                            onDismiss = { finish() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntent(intent)
    }

    private fun parseIntent(intent: Intent?) {
        if (intent == null) return
        val reqId = intent.getStringExtra("EXTRA_REQ_ID") ?: return
        val patientName = intent.getStringExtra("EXTRA_PATIENT_NAME") ?: "জরুরি রক্তের প্রয়োজন"
        val bloodGroup = intent.getStringExtra("EXTRA_BLOOD_GROUP") ?: "O+"
        val bagsCount = intent.getLongExtra("EXTRA_BAGS_COUNT", 1L)
        val locationName = intent.getStringExtra("EXTRA_LOCATION_NAME")
        val whatsapp = intent.getStringExtra("EXTRA_WHATSAPP") ?: ""
        val reason = intent.getStringExtra("EXTRA_REASON")
        val lat = if (intent.hasExtra("EXTRA_LAT")) intent.getDoubleExtra("EXTRA_LAT", 0.0) else null
        val lon = if (intent.hasExtra("EXTRA_LON")) intent.getDoubleExtra("EXTRA_LON", 0.0) else null
        val dist = if (intent.hasExtra("EXTRA_DISTANCE_KM")) intent.getDoubleExtra("EXTRA_DISTANCE_KM", 0.0) else null

        currentRequest = BloodRequest(
            requestId = reqId,
            patientName = patientName,
            bloodGroup = bloodGroup,
            bagsCount = bagsCount,
            locationName = locationName,
            whatsappNumber = whatsapp,
            reason = reason,
            latitude = lat,
            longitude = lon
        )
        currentDistanceKm = dist
    }
}
