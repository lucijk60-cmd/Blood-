package com.example.ui.request

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.BloodRequest
import com.example.data.repository.BloodAlertRepository
import com.example.util.EmergencyNotificationHelper
import com.example.util.GeoUtils
import com.example.util.LocationHelper
import com.example.util.WhatsAppHelper
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.launch

@Composable
fun BloodRequestScreen(
    currentUserId: String,
    repository: BloodAlertRepository,
    userLat: Double?,
    userLon: Double?,
    onRequestSubmitted: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var patientName by remember { mutableStateOf("") }
    var selectedBloodGroup by remember { mutableStateOf("") }
    var bagsCount by remember { mutableIntStateOf(1) }
    var reason by remember { mutableStateOf("") }
    var whatsappNumber by remember { mutableStateOf("") }
    var locationName by remember { mutableStateOf("") }

    var useDeviceLocation by remember { mutableStateOf(userLat != null && userLon != null) }
    var requestLat by remember { mutableStateOf<Double?>(userLat) }
    var requestLon by remember { mutableStateOf<Double?>(userLon) }
    var requestAccuracy by remember { mutableStateOf<Float?>(null) }
    var detectedAddressSnippet by remember { mutableStateOf<String?>(null) }
    var isDetectingLocation by remember { mutableStateOf(false) }

    var showConfirmDialog by remember { mutableStateOf(false) }
    var showHospitalDialog by remember { mutableStateOf(false) }
    var hospitalSearchQuery by remember { mutableStateOf("") }
    var isSubmitting by remember { mutableStateOf(false) }

    val bloodGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    fun detectAccurateLocation() {
        if (!GeoUtils.isLocationServiceEnabled(context)) {
            Toast.makeText(context, "অনুগ্রহ করে ডিভাইসের জিপিএস চালু করুন।", Toast.LENGTH_LONG).show()
            LocationHelper.openLocationSettings(context)
            return
        }

        isDetectingLocation = true
        LocationHelper.fetchAccurateLocation(
            context = context,
            scope = scope,
            onSuccess = { details ->
                isDetectingLocation = false
                requestLat = details.latitude
                requestLon = details.longitude
                requestAccuracy = details.accuracy
                detectedAddressSnippet = details.addressSnippet
                if (locationName.isBlank() && !details.addressSnippet.isNullOrBlank()) {
                    locationName = details.addressSnippet
                }
                Toast.makeText(context, "সঠিক জিপিএস অবস্থান সনাক্ত হয়েছে!", Toast.LENGTH_SHORT).show()
            },
            onError = { errMsg ->
                isDetectingLocation = false
                Toast.makeText(context, errMsg, Toast.LENGTH_SHORT).show()
            }
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (fineGranted || coarseGranted) {
            useDeviceLocation = true
            detectAccurateLocation()
        } else {
            useDeviceLocation = false
            Toast.makeText(context, "লোকেশন অনুমতি প্রদান করা হয়নি।", Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        if (requestLat != null && requestLon != null && detectedAddressSnippet == null) {
            scope.launch {
                detectedAddressSnippet = GeoUtils.getAddressFromCoordinates(context, requestLat!!, requestLon!!)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFFBFBFB))
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        // Top Banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFC62828)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Emergency,
                        contentDescription = null,
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "জরুরি রক্তের আবেদন ফরম",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFC62828)
                    )
                    Text(
                        text = "আবেদন জমা দিলে ৩০ কিলোমিটার এলাকার উপযুক্ত রক্তদাতাদের সতর্কবার্তা পৌঁছাবে।",
                        fontSize = 12.sp,
                        color = Color(0xFF555555)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Form Fields
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {

                // 1. Patient / Contact Person Name
                Text(
                    text = "১. রোগী বা যোগাযোগের ব্যক্তির নাম *",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF222222)
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = patientName,
                    onValueChange = { patientName = it },
                    placeholder = { Text("যেমন: মোহাম্মদ রহিম / আয়েশা খাতুন") },
                    modifier = Modifier.fillMaxWidth().testTag("input_patient_name"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Blood Group
                Text(
                    text = "২. প্রয়োজনীয় রক্তের গ্রুপ *",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF222222)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bloodGroups.take(4).forEach { bg ->
                        BloodGroupSelectButton(
                            group = bg,
                            isSelected = selectedBloodGroup == bg,
                            onClick = { selectedBloodGroup = bg }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bloodGroups.drop(4).forEach { bg ->
                        BloodGroupSelectButton(
                            group = bg,
                            isSelected = selectedBloodGroup == bg,
                            onClick = { selectedBloodGroup = bg }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 3. Bags Count
                Text(
                    text = "৩. রক্তের ব্যাগের সংখ্যা *",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF222222)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF7F7F7), RoundedCornerShape(10.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${GeoUtils.toBengaliNumber(bagsCount)} ব্যাগ রক্ত প্রয়োজন",
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (bagsCount > 1) bagsCount-- },
                            enabled = bagsCount > 1,
                            modifier = Modifier.testTag("button_decrement_bags")
                        ) {
                            Icon(imageVector = Icons.Default.Remove, contentDescription = "কমান")
                        }
                        Text(
                            text = GeoUtils.toBengaliNumber(bagsCount),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        IconButton(
                            onClick = { if (bagsCount < 10) bagsCount++ },
                            enabled = bagsCount < 10,
                            modifier = Modifier.testTag("button_increment_bags")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = "বাড়ান")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 4. Reason (Optional)
                Text(
                    text = "৪. রক্ত চাওয়ার কারণ (ঐচ্ছিক)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF222222)
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    placeholder = { Text("যেমন: সিজারিয়ান অপারেশন, থ্যালাসেমিয়া, ডেঙ্গু") },
                    modifier = Modifier.fillMaxWidth().testTag("input_reason"),
                    maxLines = 2
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 5. WhatsApp Contact Number
                Text(
                    text = "৫. হোয়াটসঅ্যাপ নম্বর *",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF222222)
                )
                Text(
                    text = "রক্তদাতারা সরাসরি এই নম্বরে WhatsApp-এ যোগাযোগ করবেন",
                    fontSize = 11.sp,
                    color = Color(0xFF777777)
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = whatsappNumber,
                    onValueChange = { whatsappNumber = it },
                    placeholder = { Text("017XXXXXXXX") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Default.Phone, contentDescription = null, tint = Color(0xFFC62828))
                    },
                    modifier = Modifier.fillMaxWidth().testTag("input_whatsapp_number"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 6. Hospital / Medical Center / Location Area
                Text(
                    text = "৬. হাসপাতাল বা মেডিকেল সেন্টার নির্বাচন *",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = Color(0xFF222222)
                )
                Spacer(modifier = Modifier.height(6.dp))

                // One-Click Famous Hospital / Medical College Picker Button
                Surface(
                    onClick = { showHospitalDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE)),
                    modifier = Modifier.fillMaxWidth().testTag("button_open_hospital_picker")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFDBEAFE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Directions,
                                    contentDescription = null,
                                    tint = Color(0xFF1D4ED8),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (locationName.isNotBlank()) locationName else "হাসপাতাল বা মেডিকেল কলেজ নির্বাচন করুন",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (locationName.isNotBlank()) Color(0xFF1E3A8A) else Color(0xFF1D4ED8)
                                )
                                Text(
                                    text = "ঢাকা মেডিকেল, পিজি, হৃদরোগ, সিএমসিএইচ সহ ২০+ হাসপাতাল",
                                    fontSize = 11.sp,
                                    color = Color(0xFF3B82F6)
                                )
                            }
                        }
                        Text(
                            text = "বাছাই ➔",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1D4ED8)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = locationName,
                    onValueChange = { locationName = it },
                    placeholder = { Text("অথবা নিজে হাসপাতালের নাম লিখুন...") },
                    modifier = Modifier.fillMaxWidth().testTag("input_hospital_name"),
                    singleLine = true
                )

                if (!detectedAddressSnippet.isNullOrBlank() && locationName != detectedAddressSnippet) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE8F5E9))
                            .clickable { locationName = detectedAddressSnippet!! }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "📍 জিপিএস সনাক্ত এলাকা: $detectedAddressSnippet (ট্যাপ করে বসান)",
                            fontSize = 12.sp,
                            color = Color(0xFF1B5E20),
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 7. Advanced Device Location Card with Accuracy, Maps & Geocoding
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (requestLat != null) Color(0xFFF1F8E9) else Color(0xFFF7F7F7)
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (requestLat != null) Color(0xFFA5D6A7) else Color(0xFFE0E0E0)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.LocationOn,
                                        contentDescription = null,
                                        tint = if (requestLat != null) Color(0xFF2E7D32) else Color(0xFFC62828),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "সঠিক জিপিএস অবস্থান সংযুক্তি",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    )
                                }
                                Text(
                                    text = if (requestLat != null) {
                                        "লাইভ জিপিএস সক্রিয় 🟢 ${GeoUtils.formatAccuracyBengali(requestAccuracy)}"
                                    } else {
                                        "কাছাকাছি ৩০ কিমি রক্তদাতাদের নির্ভুল সতর্কতা পাঠাতে আবশ্যক"
                                    },
                                    fontSize = 11.sp,
                                    color = if (requestLat != null) Color(0xFF2E7D32) else Color(0xFF666666)
                                )
                            }
                            Switch(
                                checked = useDeviceLocation,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        val hasFine = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.ACCESS_FINE_LOCATION
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasFine) {
                                            useDeviceLocation = true
                                            detectAccurateLocation()
                                        } else {
                                            locationPermissionLauncher.launch(
                                                arrayOf(
                                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                                )
                                            )
                                        }
                                    } else {
                                        useDeviceLocation = false
                                        requestLat = null
                                        requestLon = null
                                        requestAccuracy = null
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFC62828)),
                                modifier = Modifier.testTag("switch_device_location")
                            )
                        }

                        if (useDeviceLocation && requestLat != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = Color(0xFFC8E6C9), thickness = 0.8.dp)
                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = if (!detectedAddressSnippet.isNullOrBlank()) "📍 $detectedAddressSnippet" else "📍 জিপিএস কোঅর্ডিনেট সংরক্ষিত (${String.format(java.util.Locale.US, "%.4f, %.4f", requestLat, requestLon)})",
                                fontSize = 12.sp,
                                color = Color(0xFF1B5E20),
                                fontWeight = FontWeight.Medium
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { detectAccurateLocation() },
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    enabled = !isDetectingLocation,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isDetectingLocation) {
                                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                    } else {
                                        Text("🔄 জিপিএস রিফ্রেশ", fontSize = 11.sp)
                                    }
                                }

                                Button(
                                    onClick = {
                                        GeoUtils.openGoogleMapsDirections(
                                            context = context,
                                            lat = requestLat!!,
                                            lon = requestLon!!,
                                            label = locationName.ifBlank { "রক্তদানের স্থান" }
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF15803D)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.weight(1.2f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Map,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("🗺️ ম্যাপে দেখুন", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Submit Button
                Button(
                    onClick = {
                        val cleanedPhone = WhatsAppHelper.cleanPhoneNumber(whatsappNumber)
                        if (patientName.isBlank()) {
                            Toast.makeText(context, "দয়া করে রোগীর নাম লিখুন।", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (selectedBloodGroup.isBlank()) {
                            Toast.makeText(context, "দয়া করে রোগীর রক্তের গ্রুপ নির্বাচন করুন।", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (whatsappNumber.isBlank() || cleanedPhone.length < 10) {
                            Toast.makeText(context, "দয়া করে সঠিক হোয়াটসঅ্যাপ নম্বর প্রদান করুন।", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        showConfirmDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("submit_request_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) {
                    Icon(imageVector = Icons.Default.Emergency, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "জরুরি আবেদন জমা দিন",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    // Confirmation Dialog before submission
    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showConfirmDialog = false },
            title = {
                Text(
                    text = "আবেদন নিশ্চিতকরণ",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFC62828)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("আপনি কি নিম্নলিখিত তথ্য দিয়ে জরুরি রক্তের আবেদন প্রচার করতে চান?")
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("• রোগী: $patientName", fontWeight = FontWeight.Medium)
                    Text("• রক্তের গ্রুপ: $selectedBloodGroup (${GeoUtils.toBengaliNumber(bagsCount)} ব্যাগ)", fontWeight = FontWeight.SemiBold, color = Color(0xFFC62828))
                    Text("• WhatsApp: $whatsappNumber")
                    if (locationName.isNotBlank()) {
                        Text("• এলাকা: $locationName")
                    }
                    if (requestLat != null) {
                        Text("• অবস্থান: ৩০ কিমি ব্যাসার্ধের রক্তদাতাদের সতর্কবার্তা পাঠানো হবে।", color = Color(0xFF2E7D32), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        isSubmitting = true
                        scope.launch {
                            val request = BloodRequest(
                                userId = currentUserId,
                                patientName = patientName.trim(),
                                bloodGroup = selectedBloodGroup,
                                bagsCount = bagsCount.toLong(),
                                reason = reason.trim().ifBlank { null },
                                whatsappNumber = whatsappNumber.trim(),
                                latitude = requestLat,
                                longitude = requestLon,
                                locationName = locationName.trim().ifBlank { null },
                                status = "ACTIVE"
                            )

                            val result = repository.createBloodRequest(request)
                            isSubmitting = false
                            showConfirmDialog = false

                            result.onSuccess { reqId ->
                                Toast.makeText(
                                    context,
                                    "জরুরি রক্তের আবেদন সফলভাবে প্রচারিত হয়েছে!",
                                    Toast.LENGTH_LONG
                                ).show()

                                // Record that this device created this request so it does not alert the poster
                                com.example.service.BloodAlertForegroundService.recordOwnCreatedRequest(context, reqId)

                                onRequestSubmitted()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "আবেদন জমা দিতে সমস্যা হয়েছে: ${err.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("confirm_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                    } else {
                        Text("হ্যাঁ, প্রচার করুন")
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showConfirmDialog = false },
                    enabled = !isSubmitting
                ) {
                    Text("সংশোধন করুন")
                }
            }
        )
    }

    // Curated Bangladesh Hospital / Medical Center Quick Selector Dialog
    if (showHospitalDialog) {
        val filteredHospitals = remember(hospitalSearchQuery) {
            if (hospitalSearchQuery.isBlank()) {
                GeoUtils.BANGLADESH_HOSPITALS
            } else {
                GeoUtils.BANGLADESH_HOSPITALS.filter {
                    it.name.contains(hospitalSearchQuery, ignoreCase = true) ||
                            it.district.contains(hospitalSearchQuery, ignoreCase = true) ||
                            it.division.contains(hospitalSearchQuery, ignoreCase = true)
                }
            }
        }

        AlertDialog(
            onDismissRequest = { showHospitalDialog = false },
            title = {
                Column {
                    Text(
                        text = "🏥 হাসপাতাল বা মেডিকেল কলেজ নির্বাচন",
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1D4ED8)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = hospitalSearchQuery,
                        onValueChange = { hospitalSearchQuery = it },
                        placeholder = { Text("হাসপাতাল বা জেলা খুঁজুন...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF1D4ED8)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredHospitals) { hosp ->
                        Surface(
                            onClick = {
                                locationName = hosp.name
                                requestLat = hosp.latitude
                                requestLon = hosp.longitude
                                useDeviceLocation = true
                                showHospitalDialog = false
                                hospitalSearchQuery = ""
                                Toast.makeText(context, "নির্বাচিত: ${hosp.name}", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = hosp.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1E293B)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "📍 ${hosp.district}, ${hosp.division}",
                                        fontSize = 12.sp,
                                        color = Color(0xFF64748B)
                                    )
                                    Text(
                                        text = "ট্যাপ করে সিলেক্ট ➔",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF1D4ED8)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { showHospitalDialog = false }) {
                    Text("বন্ধ করুন")
                }
            }
        )
    }
}

@Composable
private fun BloodGroupSelectButton(
    group: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 68.dp, height = 42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Color(0xFFC62828) else Color(0xFFF2F2F2))
            .clickable(onClick = onClick)
            .testTag("blood_group_$group"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = group,
            color = if (isSelected) Color.White else Color(0xFF333333),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 15.sp
        )
    }
}
