package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.filled.AdminPanelSettings
import com.example.BuildConfig
import com.example.data.model.AdminUser
import com.example.data.model.BloodRequest
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import android.os.Build
import com.example.ui.admin.AdminControlScreen
import com.example.ui.alert.EmergencyAlertPopupDialog
import com.example.ui.auth.AuthScreen
import com.example.ui.chat.DonorHealthChatScreen
import com.example.ui.home.HomeScreen
import com.example.ui.profile.DonorProfileDialog
import com.example.ui.request.BloodRequestScreen
import com.example.ui.social.SocialMediaScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.EmergencyNotificationHelper
import com.example.util.GeoUtils
import com.example.util.LocationDetails
import com.example.util.LocationHelper
import com.google.android.gms.location.LocationServices
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EmergencyNotificationHelper.createNotificationChannel(this)

        // Start 24/7 background blood alert listener service
        com.example.service.BloodAlertForegroundService.startService(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                MainApp()
            }
        }
    }
}

@Composable
fun MainApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { FirebaseAuth.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { currentAuth ->
            currentUser = currentAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = auth.currentUser
            }
        )
    } else {
        val uid = currentUser!!.uid
        val currentEmail = currentUser!!.email
        val isSuperAdmin = AdminUser.isSuperAdmin(currentEmail)
        val repository = remember(context) { BloodAlertRepository(context) }

        val adminsList by repository.observeAdmins().collectAsState(initial = emptyList())
        val isAdmin = isSuperAdmin || adminsList.any { it.email.equals(currentEmail, ignoreCase = true) }



        // Navigation state: 0 = Home, 1 = Blood Request Form, 2 = Donor Health Chat, 3 = Admin
        var selectedTab by remember { mutableIntStateOf(0) }
        var showProfileDialog by remember { mutableStateOf(false) }

        // Mobile Screen Emergency Alert Dialog state (like Screenshot_20261013-224331)
        var activeEmergencyAlert by remember { mutableStateOf<BloodRequest?>(null) }
        var alertDistanceKm by remember { mutableStateOf<Double?>(null) }

        // High-accuracy live GPS coordinates & geocoded address
        var userLat by remember { mutableStateOf<Double?>(null) }
        var userLon by remember { mutableStateOf<Double?>(null) }
        var userAccuracy by remember { mutableStateOf<Float?>(null) }
        var userAddressSnippet by remember { mutableStateOf<String?>(null) }

        fun updateLocationFromDetails(details: LocationDetails) {
            userLat = details.latitude
            userLon = details.longitude
            userAccuracy = details.accuracy
            userAddressSnippet = details.addressSnippet

            // Cache locally for Background Service
            com.example.service.BloodAlertForegroundService.saveUserLocation(
                context, details.latitude, details.longitude
            )

            // Auto sync coordinates to Firestore so other users & 30km radius system can detect this donor
            scope.launch {
                repository.autoSyncUserProfile(
                    uid = uid,
                    name = currentUser?.displayName,
                    email = currentEmail,
                    latitude = details.latitude,
                    longitude = details.longitude,
                    locationName = details.addressSnippet
                )
            }
        }

        fun refreshUserLocation() {
            val hasFine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            if (hasFine || hasCoarse) {
                LocationHelper.fetchAccurateLocation(
                    context = context,
                    scope = scope,
                    onSuccess = { details ->
                        updateLocationFromDetails(details)
                    },
                    onError = { msg ->
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }

        // Composite permission list (Location + Notifications on Android 13+)
        val permissionList = remember {
            val list = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                list.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            list.toTypedArray()
        }

        // Permission launcher
        val requiredPermissionsLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { perms ->
            val hasLoc = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (hasLoc) {
                refreshUserLocation()
            }
        }

        // Real-time continuous location updates while active
        DisposableEffect(Unit) {
            val hasFine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            var locationCallback: com.google.android.gms.location.LocationCallback? = null
            if (hasFine || hasCoarse) {
                refreshUserLocation()
                locationCallback = LocationHelper.startRealtimeLocationUpdates(
                    context = context,
                    scope = scope,
                    onLocationUpdate = { details ->
                        updateLocationFromDetails(details)
                    }
                )
            }

            onDispose {
                locationCallback?.let { LocationHelper.stopLocationUpdates(context, it) }
            }
        }

        // Realtime data from Firestore
        val profile by repository.observeUserProfile(uid).collectAsState(initial = null)
        val activeRequests by repository.observeActiveRequests().collectAsState(initial = emptyList())

        // Handle intent from Push Notification tap to show the request details dialog immediately
        val activity = context as? androidx.activity.ComponentActivity
        val intentReqId = activity?.intent?.getStringExtra("EXTRA_REQ_ID")
        LaunchedEffect(intentReqId, activeRequests) {
            if (!intentReqId.isNullOrBlank()) {
                selectedTab = 0
                val target = activeRequests.find { it.requestId == intentReqId }
                    ?: BloodRequest(
                        requestId = intentReqId,
                        patientName = activity.intent.getStringExtra("EXTRA_PATIENT_NAME") ?: "জরুরি রক্তের প্রয়োজন",
                        bloodGroup = activity.intent.getStringExtra("EXTRA_BLOOD_GROUP") ?: "O+",
                        bagsCount = activity.intent.getLongExtra("EXTRA_BAGS_COUNT", 1L),
                        locationName = activity.intent.getStringExtra("EXTRA_LOCATION_NAME"),
                        whatsappNumber = activity.intent.getStringExtra("EXTRA_WHATSAPP") ?: "",
                        reason = activity.intent.getStringExtra("EXTRA_REASON")
                    )
                activeEmergencyAlert = target
                alertDistanceKm = if (activity.intent.hasExtra("EXTRA_DISTANCE_KM")) {
                    activity.intent.getDoubleExtra("EXTRA_DISTANCE_KM", 0.0)
                } else null
                activity.intent.removeExtra("EXTRA_REQ_ID")
            }
        }

        // Auto-initialize profile, sync FCM token, request permissions, and start background monitor
        LaunchedEffect(uid) {
            // Auto-initialize user in Firestore
            repository.autoSyncUserProfile(
                uid = uid,
                name = currentUser?.displayName,
                email = currentEmail
            )

            // Check permissions and prompt automatically if not yet granted
            val hasFine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else true

            if (!hasFine || !hasNotif) {
                requiredPermissionsLauncher.launch(permissionList)
            } else {
                refreshUserLocation()
            }

            com.example.service.BloodAlertFCMService.syncFCMTokenWithFirestore(context, uid)
            com.example.service.BloodAlertForegroundService.startService(context)
        }

        // Cache donor profile so background service can check blood compatibility
        LaunchedEffect(profile) {
            profile?.let { p ->
                com.example.service.BloodAlertForegroundService.saveDonorProfileCache(
                    context,
                    p.bloodGroup,
                    p.isAvailableDonor
                )
            }
        }

        // New accounts have no blood group yet: ask once so they can opt in as donors.
        val needsBloodGroup = profile?.let { it.bloodGroup.isBlank() } == true
        LaunchedEffect(needsBloodGroup) {
            if (needsBloodGroup) showProfileDialog = true
        }

        // Emergency Blood Notification Trigger (excludes own requests & prevents duplicates)
        LaunchedEffect(activeRequests, userLat, userLon, profile) {
            val donorLat = userLat
            val donorLon = userLon
            val myGroup = profile?.bloodGroup.orEmpty()
            val isAvailableDonor = profile?.isAvailableDonor == true
            val notificationsOn = (profile?.notificationsEnabled ?: true) &&
                    isAvailableDonor && myGroup.isNotBlank()

            val servicePrefs = context.getSharedPreferences("blood_alert_service_prefs", Context.MODE_PRIVATE)
            val ownCreatedIds = servicePrefs.getStringSet("own_created_req_ids", emptySet()) ?: emptySet()

            if (notificationsOn) {
                val now = System.currentTimeMillis()
                for (req in activeRequests) {
                    val isOwnRequest = req.userId == uid ||
                            (currentEmail != null && req.userId.equals(currentEmail, ignoreCase = true)) ||
                            ownCreatedIds.contains(req.requestId)

                    if (!isOwnRequest) {
                        // Only alert when this donor's blood group can serve the patient
                        if (!GeoUtils.isBloodCompatible(myGroup, req.bloodGroup)) continue

                        // Exclude stale requests (>30 minutes old) from triggering active alerts
                        val createdAtMillis = req.createdAt?.toDate()?.time
                        val isRecent = createdAtMillis == null || (now - createdAtMillis) <= 30 * 60 * 1000L
                        if (!isRecent) continue

                        val isDonorLocValid = com.example.service.BloodAlertForegroundService.isValidCoordinate(donorLat, donorLon)
                        val isPatientLocValid = com.example.service.BloodAlertForegroundService.isValidCoordinate(req.latitude, req.longitude)

                        var dist: Double? = null
                        if (isDonorLocValid && isPatientLocValid) {
                            dist = GeoUtils.calculateDistanceKm(
                                donorLat!!, donorLon!!, req.latitude!!, req.longitude!!
                            )
                        }

                        // Enforce 30 KM radius: Only notify if within 30 km
                        if (dist != null && dist > GeoUtils.ALERT_RADIUS_KM) {
                            continue
                        }

                        // Atomic claim: if already notified by Background Service, this safely returns false
                        if (com.example.service.BloodAlertForegroundService.claimAlertNotification(context, req.requestId)) {
                            EmergencyNotificationHelper.sendEmergencyAlertNotification(
                                context = context,
                                request = req,
                                distanceKm = dist
                            )
                        }
                    }
                }
            }
        }

        // BackHandler for sub-tabs. Social media owns its own navigation bar.
        BackHandler(enabled = selectedTab != 0 && selectedTab != 4) {
            selectedTab = 0
        }

        Scaffold(
            bottomBar = {
                if (selectedTab != 4) {
                    NavigationBar(
                        containerColor = Color.White,
                        tonalElevation = 8.dp
                    ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = "মূল পাতা",
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = { Text("Home", fontSize = 11.sp, fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFFC62828),
                            selectedTextColor = Color(0xFFC62828),
                            indicatorColor = Color(0xFFFFEBEE)
                        ),
                        modifier = Modifier.testTag("nav_item_home")
                    )

                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Emergency,
                                contentDescription = "রক্তের আবেদন",
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = { Text("Blood Request", fontSize = 11.sp, fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFFC62828),
                            selectedTextColor = Color(0xFFC62828),
                            indicatorColor = Color(0xFFFFEBEE)
                        ),
                        modifier = Modifier.testTag("nav_item_request")
                    )

                    NavigationBarItem(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = "স্বাস্থ্য পরামর্শ",
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = { Text("Health Chat", fontSize = 11.sp, fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Normal) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color(0xFFC62828),
                            selectedTextColor = Color(0xFFC62828),
                            indicatorColor = Color(0xFFFFEBEE)
                        ),
                        modifier = Modifier.testTag("nav_item_health_chat")
                    )

                    if (isAdmin) {
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = "অ্যাডমিন",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text(if (isSuperAdmin) "Super Admin" else "Admin", fontSize = 10.sp, fontWeight = if (selectedTab == 3) FontWeight.Bold else FontWeight.Normal) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color(0xFFC62828),
                                selectedTextColor = Color(0xFFC62828),
                                indicatorColor = Color(0xFFFFEBEE)
                            ),
                            modifier = Modifier.testTag("nav_item_admin")
                        )
                    }

                        NavigationBarItem(
                            selected = selectedTab == 4,
                            onClick = { selectedTab = 4 },
                            icon = {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = "সোশ্যাল মিডিয়া",
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = { Text("Social Media", fontSize = 10.sp, fontWeight = FontWeight.Bold) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Color(0xFFC62828),
                                selectedTextColor = Color(0xFFC62828),
                                indicatorColor = Color(0xFFFFEBEE)
                            ),
                            modifier = Modifier.testTag("nav_item_social_media")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when (selectedTab) {
                    0 -> HomeScreen(
                        currentUserId = uid,
                        userProfile = profile,
                        requests = activeRequests,
                        userLat = userLat,
                        userLon = userLon,
                        userAccuracy = userAccuracy,
                        userAddressSnippet = userAddressSnippet,
                        repository = repository,
                        isAdmin = isAdmin,
                        isSuperAdmin = isSuperAdmin,
                        onOpenAdmin = { selectedTab = 3 },
                        onNavigateToCreateRequest = { selectedTab = 1 },
                        onOpenProfile = { showProfileDialog = true },
                        onEnableLocationClicked = {
                            if (!GeoUtils.isLocationServiceEnabled(context)) {
                                Toast.makeText(context, "অনুগ্রহ করে ডিভাইসের জিপিএস চালু করুন।", Toast.LENGTH_LONG).show()
                                LocationHelper.openLocationSettings(context)
                            } else {
                                requiredPermissionsLauncher.launch(permissionList)
                            }
                        },
                        onRefreshLocation = {
                            refreshUserLocation()
                            Toast.makeText(context, "জিপিএস অবস্থান রিফ্রেশ করা হচ্ছে...", Toast.LENGTH_SHORT).show()
                        },
                        onTriggerTestAlert = {
                            // Triggers realistic mobile screen alert (matching Screenshot_20261013-224331)
                            val testAlert = BloodRequest(
                                requestId = "test_alert_${System.currentTimeMillis()}",
                                userId = "test_alert_system",
                                patientName = "হাসান মাহমুদ (আইসিইউ রোগী)",
                                bloodGroup = profile?.bloodGroup?.takeIf { it.isNotBlank() } ?: "O+",
                                bagsCount = 2L,
                                locationName = "ঢাকা মেডিকেল কলেজ হাসপাতাল (জরুরি সার্জারি ব্লক)",
                                latitude = (userLat ?: 23.726) + 0.015,
                                longitude = (userLon ?: 90.397) + 0.015,
                                whatsappNumber = "01700000000",
                                reason = "জরুরি ওপেন হার্ট সার্জারি ও তীব্র রক্তক্ষরণ"
                            )
                            EmergencyNotificationHelper.sendEmergencyAlertNotification(
                                context = context,
                                request = testAlert,
                                distanceKm = 2.4
                            )
                            Toast.makeText(
                                context,
                                "🔔 টেস্ট নোটিফিকেশন পাঠানো হয়েছে! উপরে নোটিফিকেশন ড্রয়ার চেক করুন এবং WhatsApp বাটনে চাপুন।",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    )
                    1 -> BloodRequestScreen(
                        currentUserId = uid,
                        repository = repository,
                        userLat = userLat,
                        userLon = userLon,
                        onRequestSubmitted = { selectedTab = 0 }
                    )
                    2 -> DonorHealthChatScreen()
                    3 -> AdminControlScreen(
                        repository = repository,
                        onBack = { selectedTab = 0 }
                    )
                    4 -> SocialMediaScreen(
                        currentUserId = uid,
                        currentEmail = currentEmail,
                        userProfile = profile,
                        repository = repository,
                        onReturnToBloodHome = { selectedTab = 0 }
                    )
                }
            }

            if (showProfileDialog) {
                DonorProfileDialog(
                    currentProfile = profile,
                    onSaveProfile = { updated ->
                        scope.launch {
                            repository.saveUserProfile(updated)
                        }
                    },
                    onSignOut = {
                        auth.signOut()
                    },
                    onDismiss = { showProfileDialog = false }
                )
            }

            // Mobile Screen Emergency Alert Dialog Popup (matching Screenshot_20261013-224331)
            activeEmergencyAlert?.let { alertReq ->
                EmergencyAlertPopupDialog(
                    request = alertReq,
                    distanceKm = alertDistanceKm,
                    onDismiss = { activeEmergencyAlert = null }
                )
            }


        }
    }
}
