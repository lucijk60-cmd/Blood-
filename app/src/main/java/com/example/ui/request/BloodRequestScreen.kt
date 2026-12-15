package com.example.ui.request

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.BloodRequest
import com.example.data.repository.BloodAlertRepository
import com.example.service.BloodAlertForegroundService
import com.example.ui.components.BloodGroupSelectorGrid
import com.example.ui.theme.LocalAppSemanticColors
import com.example.ui.theme.NumericLatinFontFamily
import com.example.util.GeoUtils
import com.example.util.LocationHelper
import com.example.util.SafeUrlValidator
import kotlinx.coroutines.launch
import java.util.Locale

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
    val semantic = LocalAppSemanticColors.current

    var patientName by remember { mutableStateOf("") }
    var selectedBloodGroup by remember { mutableStateOf("A+") }
    var bagsCount by remember { mutableIntStateOf(1) }
    var reason by remember { mutableStateOf("") }
    var whatsappNumber by remember { mutableStateOf("") }
    var locationName by remember { mutableStateOf("") }

    var patientNameError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var locationError by remember { mutableStateOf<String?>(null) }

    var useDeviceLocation by remember { mutableStateOf(userLat != null && userLon != null) }
    var requestLat by remember { mutableStateOf(userLat) }
    var requestLon by remember { mutableStateOf(userLon) }
    var requestAccuracy by remember { mutableStateOf<Float?>(null) }
    var detectedAddressSnippet by remember { mutableStateOf<String?>(null) }
    var isDetectingLocation by remember { mutableStateOf(false) }

    var showConfirmDialog by remember { mutableStateOf(false) }
    var showHospitalDialog by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }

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
                    locationError = null
                }
                Toast.makeText(context, "সঠিক জিপিএস অবস্থান সনাক্ত হয়েছে।", Toast.LENGTH_SHORT).show()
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

    LaunchedEffect(requestLat, requestLon) {
        if (requestLat != null && requestLon != null && detectedAddressSnippet == null) {
            detectedAddressSnippet = GeoUtils.getAddressFromCoordinates(context, requestLat!!, requestLon!!)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Callout
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Emergency,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "জরুরি রক্তের আবেদন ফরম",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "আবেদন জমা দিলে ৩০ কিমি এলাকার উপযুক্ত রক্তদাতাদের কাছে সতর্কবার্তা পৌঁছাবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Clinical Request Form Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semantic.cardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Patient / Contact Name
                Column {
                    Text(
                        text = "১. রোগী বা যোগাযোগের ব্যক্তির নাম *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = patientName,
                        onValueChange = {
                            patientName = it
                            patientNameError = null
                        },
                        placeholder = { Text("যেমন: মোহাম্মদ রহিম / আয়েশা খাতুন") },
                        isError = patientNameError != null,
                        supportingText = patientNameError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_patient_name"),
                        singleLine = true
                    )
                }

                // 2. Blood Group Selector
                Column {
                    Text(
                        text = "২. প্রয়োজনীয় রক্তের গ্রুপ *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    BloodGroupSelectorGrid(
                        selectedGroup = selectedBloodGroup,
                        onSelectGroup = { selectedBloodGroup = it },
                        testTagPrefix = "blood_group"
                    )
                }

                // 3. Bags Count Stepper
                Column {
                    Text(
                        text = "৩. রক্তের ব্যাগের সংখ্যা *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.subtleSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "${GeoUtils.toBengaliNumber(bagsCount)} ব্যাগ রক্ত প্রয়োজন",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { if (bagsCount > 1) bagsCount-- },
                                    enabled = bagsCount > 1,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("button_decrement_bags")
                                ) {
                                    Icon(imageVector = Icons.Rounded.Remove, contentDescription = "ব্যাগ কমান")
                                }
                                Text(
                                    text = GeoUtils.toBengaliNumber(bagsCount),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                                IconButton(
                                    onClick = { if (bagsCount < 10) bagsCount++ },
                                    enabled = bagsCount < 10,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("button_increment_bags")
                                ) {
                                    Icon(imageVector = Icons.Rounded.Add, contentDescription = "ব্যাগ বাড়ান")
                                }
                            }
                        }
                    }
                }

                // 4. Reason (Optional)
                Column {
                    Text(
                        text = "৪. রক্ত চাওয়ার কারণ (ঐচ্ছিক)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        placeholder = { Text("যেমন: সিজারিয়ান অপারেশন, থ্যালাসেমিয়া, ডেঙ্গু") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_reason"),
                        maxLines = 2
                    )
                }

                // 5. WhatsApp Number
                Column {
                    Text(
                        text = "৫. হোয়াটসঅ্যাপ / যোগাযোগের নম্বর *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "রক্তদাতারা সরাসরি এই নম্বরে WhatsApp বা কলের মাধ্যমে যোগাযোগ করবেন",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = whatsappNumber,
                        onValueChange = {
                            whatsappNumber = it
                            phoneError = null
                        },
                        placeholder = { Text("017XXXXXXXX") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        isError = phoneError != null,
                        supportingText = phoneError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_whatsapp_number"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                    )
                }

                // 6. Hospital / Location Picker
                Column {
                    Text(
                        text = "৬. হাসপাতাল বা এলাকার নাম *",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        onClick = { showHospitalDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        color = semantic.infoContainer,
                        border = BorderStroke(1.dp, semantic.infoBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("button_open_hospital_picker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(semantic.infoBorder.copy(alpha = 0.5f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Directions,
                                        contentDescription = null,
                                        tint = semantic.onInfoContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (locationName.isNotBlank()) locationName else "হাসপাতাল বা মেডিকেল নির্বাচন করুন",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = semantic.onInfoContainer
                                    )
                                    Text(
                                        text = "ঢাকা মেডিকেল, পিজি, হৃদরোগ, সিএমসিএইচ সহ তালিকা থেকে বাছুন",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "বাছুন",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = semantic.onInfoContainer
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = locationName,
                        onValueChange = {
                            locationName = it
                            locationError = null
                        },
                        placeholder = { Text("অথবা নিজে হাসপাতাল ও ওয়ার্ডের নাম লিখুন...") },
                        isError = locationError != null,
                        supportingText = locationError?.let { err -> { Text(err) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_hospital_name"),
                        singleLine = true
                    )

                    if (!detectedAddressSnippet.isNullOrBlank() && locationName != detectedAddressSnippet) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    locationName = detectedAddressSnippet!!
                                    locationError = null
                                },
                            color = semantic.successContainer,
                            border = BorderStroke(1.dp, semantic.successBorder),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "জিপিএস সনাক্ত এলাকা বসান: $detectedAddressSnippet",
                                style = MaterialTheme.typography.labelMedium,
                                color = semantic.onSuccessContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // 7. GPS Attachment Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = if (requestLat != null) semantic.successContainer else semantic.subtleSurface,
                    border = BorderStroke(
                        1.dp,
                        if (requestLat != null) semantic.successBorder else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = if (requestLat != null) semantic.onSuccessContainer else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "সঠিক জিপিএস অবস্থান সংযুক্তি",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = if (requestLat != null) {
                                        "লাইভ জিপিএস সক্রিয় (${GeoUtils.formatAccuracyBengali(requestAccuracy)})"
                                    } else {
                                        "৩০ কিমির মধ্যে রক্তদাতাদের নির্ভুল অ্যালার্ট পাঠাতে সহায়ক"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (requestLat != null) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = useDeviceLocation,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        val hasFine = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.ACCESS_FINE_LOCATION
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
                                colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.testTag("switch_device_location")
                            )
                        }

                        if (useDeviceLocation && requestLat != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = semantic.successBorder)
                            Spacer(modifier = Modifier.height(8.dp))

                            Text(
                                text = if (!detectedAddressSnippet.isNullOrBlank()) {
                                    detectedAddressSnippet!!
                                } else {
                                    "জিপিএস: ${String.format(Locale.US, "%.4f, %.4f", requestLat, requestLon)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = NumericLatinFontFamily,
                                color = semantic.onSuccessContainer
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { detectAccurateLocation() },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    enabled = !isDetectingLocation,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    if (isDetectingLocation) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("রিফ্রেশ", style = MaterialTheme.typography.labelMedium)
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
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = semantic.whatsappGreen,
                                        contentColor = semantic.onWhatsappGreen
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Map,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("ম্যাপে দেখুন", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }

                // Submit CTA
                Button(
                    onClick = {
                        patientNameError = if (patientName.isBlank()) "অনুগ্রহ করে রোগীর নাম লিখুন।" else null
                        phoneError = if (!SafeUrlValidator.isValidPhoneNumber(whatsappNumber)) {
                            "সঠিক ১১ ডিজিটের মোবাইল বা WhatsApp নম্বর দিন।"
                        } else {
                            null
                        }
                        locationError = if (locationName.isBlank()) {
                            "হাসপাতাল বা এলাকার নাম প্রদান করুন।"
                        } else {
                            null
                        }

                        if (patientNameError == null && phoneError == null && locationError == null) {
                            showConfirmDialog = true
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("submit_request_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(imageVector = Icons.Rounded.Emergency, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "জরুরি আবেদন জমা দিন",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) showConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "আবেদন নিশ্চিতকরণ",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "আপনি কি নিচের তথ্য দিয়ে জরুরি রক্তের আবেদন প্রচার করতে চান?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    HorizontalDivider()
                    Text("রোগী: ${patientName.trim()}", fontWeight = FontWeight.Medium)
                    Text(
                        text = "রক্তের গ্রুপ: $selectedBloodGroup (${GeoUtils.toBengaliNumber(bagsCount)} ব্যাগ)",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("যোগাযোগ: ${whatsappNumber.trim()}")
                    Text("স্থান: ${locationName.trim()}")
                    if (requestLat != null) {
                        Text(
                            text = "অবস্থান সংযুক্ত: ৩০ কিমি ব্যাসার্ধের রক্তদাতাদের কাছে অ্যালার্ট পৌঁছাবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onSuccessContainer
                        )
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
                                locationName = locationName.trim(),
                                status = "ACTIVE"
                            )
                            val result = repository.createBloodRequest(request)
                            isSubmitting = false
                            showConfirmDialog = false

                            result.onSuccess { reqId ->
                                BloodAlertForegroundService.recordOwnCreatedRequest(context, reqId)
                                Toast.makeText(
                                    context,
                                    "জরুরি রক্তের আবেদন সফলভাবে প্রচারিত হয়েছে।",
                                    Toast.LENGTH_LONG
                                ).show()
                                onRequestSubmitted()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "আবেদন জমা দিতে সমস্যা হয়েছে: ${err.localizedMessage ?: "পুনরায় চেষ্টা করুন"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("হ্যাঁ, প্রচার করুন")
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showConfirmDialog = false },
                    enabled = !isSubmitting,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("সংশোধন করুন")
                }
            }
        )
    }

    if (showHospitalDialog) {
        HospitalPickerDialog(
            onDismiss = { showHospitalDialog = false },
            onSelectHospital = { hosp ->
                locationName = hosp.name
                locationError = null
                requestLat = hosp.latitude
                requestLon = hosp.longitude
                useDeviceLocation = true
                showHospitalDialog = false
                Toast.makeText(context, "নির্বাচিত: ${hosp.name}", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
