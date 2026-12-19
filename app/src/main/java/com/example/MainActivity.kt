package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.data.model.AdminUser
import com.example.data.model.BloodRequest
import com.example.data.repository.BloodAlertRepository
import com.example.data.repository.RequestsFeedState
import com.example.service.BloodAlertFCMService
import com.example.service.BloodAlertForegroundService
import com.example.ui.admin.AdminControlScreen
import com.example.ui.alert.EmergencyAlertPopupDialog
import com.example.ui.auth.AuthScreen
import com.example.ui.chat.DonorHealthChatScreen
import com.example.ui.home.HomeScreen
import com.example.ui.profile.DonorProfileDialog
import com.example.ui.request.BloodRequestScreen
import com.example.ui.social.SocialMediaScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.update.InAppUpdateDialog
import com.example.util.EmergencyNotificationHelper
import com.example.util.GeoUtils
import com.example.util.LocationDetails
import com.example.util.LocationHelper
import com.example.util.NotificationEligibility
import com.google.android.gms.location.LocationCallback
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class NavDestinationItem(
    val index: Int,
    val label: String,
    val contentDescription: String,
    val icon: ImageVector,
    val testTag: String
)

class MainActivity : ComponentActivity() {

    private val pendingNotificationIntentState = mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EmergencyNotificationHelper.createNotificationChannel(this)
        BloodAlertForegroundService.startService(this)
        pendingNotificationIntentState.value = intent

        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                MainApp(
                    pendingNotificationIntent = pendingNotificationIntentState.value,
                    onConsumeNotificationIntent = { pendingNotificationIntentState.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingNotificationIntentState.value = intent
    }
}

@Composable
fun MainApp(
    pendingNotificationIntent: Intent?,
    onConsumeNotificationIntent: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = remember { FirebaseAuth.getInstance() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { currentAuth ->
            currentUser = currentAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        MyApplicationTheme(darkTheme = false) {
            AuthScreen(
                onAuthSuccess = { currentUser = auth.currentUser }
            )
        }
        return
    }

    key(signedInUser.uid) {
        val uid = signedInUser.uid
        val currentEmail = signedInUser.email
        val hasVerifiedEmail = signedInUser.isEmailVerified
        val isSuperAdmin = hasVerifiedEmail && AdminUser.isSuperAdmin(currentEmail)
        val repository = remember(context) { BloodAlertRepository(context) }

        val isRegisteredAdmin by repository.observeIsAdmin(currentEmail)
            .collectAsState(initial = false)
        val isAdmin = hasVerifiedEmail && (isSuperAdmin || isRegisteredAdmin)

        // 0 = হোম, 1 = আবেদন, 2 = স্বাস্থ্য, 3 = অ্যাডমিন, 4 = কমিউনিটি
        var selectedTab by remember { mutableIntStateOf(0) }
        var showProfileDialog by remember { mutableStateOf(false) }
        var socialCreatePostRequested by remember { mutableStateOf(false) }

        var activeEmergencyAlert by remember { mutableStateOf<BloodRequest?>(null) }
        var alertDistanceKm by remember { mutableStateOf<Double?>(null) }
        var dismissedUpdateVersion by remember { mutableStateOf<Long?>(null) }

        var userLat by remember { mutableStateOf<Double?>(null) }
        var userLon by remember { mutableStateOf<Double?>(null) }
        var userAccuracy by remember { mutableStateOf<Float?>(null) }
        var userAddressSnippet by remember { mutableStateOf<String?>(null) }

        fun updateLocationFromDetails(details: LocationDetails) {
            userLat = details.latitude
            userLon = details.longitude
            userAccuracy = details.accuracy
            userAddressSnippet = details.addressSnippet

            BloodAlertForegroundService.saveUserLocation(context, details.latitude, details.longitude)
            scope.launch {
                repository.autoSyncUserProfile(
                    uid = uid,
                    name = signedInUser.displayName,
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
                    onSuccess = { updateLocationFromDetails(it) },
                    onError = { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
                )
            }
        }

        val permissionList = remember {
            buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }.toTypedArray()
        }

        val requiredPermissionsLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { perms ->
            val hasLoc = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
            if (hasLoc) refreshUserLocation()
        }

        DisposableEffect(uid) {
            val hasFine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_COARSE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED

            var locationCallback: LocationCallback? = null
            if (hasFine || hasCoarse) {
                refreshUserLocation()
                locationCallback = LocationHelper.startRealtimeLocationUpdates(
                    context = context,
                    scope = scope,
                    onLocationUpdate = { updateLocationFromDetails(it) }
                )
            }

            onDispose {
                locationCallback?.let { LocationHelper.stopLocationUpdates(context, it) }
            }
        }

        val profile by repository.observeUserProfile(uid).collectAsState(initial = null)
        var requestsRetryKey by remember { mutableIntStateOf(0) }
        val requestsFeed = remember(repository, requestsRetryKey) {
            repository.observeActiveRequestsState()
        }
        val requestsState by requestsFeed
            .collectAsState(initial = RequestsFeedState.Loading)
        val activeRequests = (requestsState as? RequestsFeedState.Ready)?.requests.orEmpty()
        var notificationResumeRetryKey by remember { mutableIntStateOf(0) }
        var hasResumedOnce by remember { mutableStateOf(false) }
        LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
            if (hasResumedOnce) notificationResumeRetryKey++
            hasResumedOnce = true
        }
        val updateConfig by repository.observeAppUpdateConfig().collectAsState(initial = null)

        val intentReqId = pendingNotificationIntent?.getStringExtra("EXTRA_REQ_ID")
        LaunchedEffect(intentReqId, activeRequests) {
            if (!intentReqId.isNullOrBlank()) {
                selectedTab = 0
                val target = activeRequests.find { it.requestId == intentReqId }
                    ?: BloodRequest(
                        requestId = intentReqId,
                        patientName = pendingNotificationIntent.getStringExtra("EXTRA_PATIENT_NAME")
                            ?: "জরুরি রক্তের প্রয়োজন",
                        bloodGroup = pendingNotificationIntent.getStringExtra("EXTRA_BLOOD_GROUP") ?: "O+",
                        bagsCount = pendingNotificationIntent.getLongExtra("EXTRA_BAGS_COUNT", 1L),
                        locationName = pendingNotificationIntent.getStringExtra("EXTRA_LOCATION_NAME"),
                        whatsappNumber = pendingNotificationIntent.getStringExtra("EXTRA_WHATSAPP") ?: "",
                        reason = pendingNotificationIntent.getStringExtra("EXTRA_REASON")
                    )
                activeEmergencyAlert = target
                alertDistanceKm = if (pendingNotificationIntent.hasExtra("EXTRA_DISTANCE_KM")) {
                    pendingNotificationIntent.getDoubleExtra("EXTRA_DISTANCE_KM", 0.0)
                } else {
                    null
                }
                pendingNotificationIntent.removeExtra("EXTRA_REQ_ID")
                onConsumeNotificationIntent()
            }
        }

        LaunchedEffect(uid) {
            repository.autoSyncUserProfile(
                uid = uid,
                name = signedInUser.displayName,
                email = currentEmail
            )

            val hasFine = ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
            val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

            if (!hasFine || !hasNotif) {
                requiredPermissionsLauncher.launch(permissionList)
            } else {
                refreshUserLocation()
            }

            BloodAlertFCMService.syncFCMTokenWithFirestore(context, uid)
            BloodAlertForegroundService.startService(context)
        }

        LaunchedEffect(profile) {
            profile?.let { p ->
                BloodAlertForegroundService.saveDonorProfileCache(
                    context = context,
                    bloodGroup = p.bloodGroup,
                    isAvailable = p.isAvailableDonor,
                    notificationsEnabled = p.notificationsEnabled
                )
            }
        }

        LaunchedEffect(activeRequests, userLat, userLon, profile, notificationResumeRetryKey) {
            val servicePrefs = context.getSharedPreferences(
                BloodAlertForegroundService.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val ownCreatedIds = servicePrefs.getStringSet(
                BloodAlertForegroundService.scopedPreferenceKey(
                    context,
                    BloodAlertForegroundService.KEY_OWN_CREATED_IDS
                ),
                emptySet()
            ) ?: emptySet()

            for (req in activeRequests) {
                val eligibility = NotificationEligibility.shouldTriggerEmergencyAlert(
                    currentUserId = uid,
                    currentUserEmail = currentEmail,
                    donorBloodGroup = profile?.bloodGroup,
                    isAvailableDonor = profile?.isAvailableDonor ?: true,
                    notificationsEnabled = profile?.notificationsEnabled ?: true,
                    donorLat = userLat,
                    donorLon = userLon,
                    request = req,
                    ownCreatedRequestIds = ownCreatedIds
                )
                if (eligibility.shouldAlert) {
                    val postResult = BloodAlertForegroundService.postAlertOnce(
                        context = context,
                        request = req,
                        distanceKm = eligibility.distanceKm
                    )
                    if (postResult != com.example.util.EmergencyNotificationResult.POSTED) {
                        android.util.Log.i("MainActivity", "Alert ${req.requestId} not posted: $postResult")
                    }
                }
            }
        }

        BackHandler(enabled = selectedTab != 0) {
            selectedTab = 0
        }

        val destinations = remember(isAdmin, isSuperAdmin) {
            buildList {
                add(NavDestinationItem(0, "হোম", "মূল পাতা", Icons.Rounded.Home, "nav_item_home"))
                add(NavDestinationItem(1, "আবেদন", "রক্তের আবেদন", Icons.Rounded.Emergency, "nav_item_request"))
                add(NavDestinationItem(2, "স্বাস্থ্য", "স্বাস্থ্য পরামর্শ", Icons.Rounded.Favorite, "nav_item_health_chat"))
                add(NavDestinationItem(4, "কমিউনিটি", "রক্তদাতা কমিউনিটি", Icons.Rounded.Public, "nav_item_social_media"))
                if (isAdmin) {
                    add(
                        NavDestinationItem(
                            index = 3,
                            label = if (isSuperAdmin) "সুপার" else "অ্যাডমিন",
                            contentDescription = "অ্যাডমিন প্যানেল",
                            icon = Icons.Rounded.AdminPanelSettings,
                            testTag = "nav_item_admin"
                        )
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    if (!useNavRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            if (selectedTab == 4) {
                                NavigationBarItem(
                                    selected = selectedTab == 0,
                                    onClick = { selectedTab = 0 },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Home,
                                            contentDescription = "মূল পাতা",
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "হোম",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_item_home")
                                )
                                NavigationBarItem(
                                    selected = true,
                                    onClick = { selectedTab = 4 },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = "কমিউনিটি ফিড",
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "ফিড",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag("nav_item_social_media")
                                )
                                NavigationBarItem(
                                    selected = false,
                                    onClick = {
                                        selectedTab = 4
                                        socialCreatePostRequested = true
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = "নতুন পোস্ট তৈরি করুন",
                                            modifier = Modifier.size(28.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "তৈরি",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_item_social_create")
                                )
                                NavigationBarItem(
                                    selected = showProfileDialog,
                                    onClick = { showProfileDialog = true },
                                    icon = {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountCircle,
                                            contentDescription = "প্রোফাইল",
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "প্রোফাইল",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (showProfileDialog) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_item_social_profile")
                                )
                            } else {
                                destinations.forEach { dest ->
                                    val isSelected = selectedTab == dest.index
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = { selectedTab = dest.index },
                                        icon = {
                                            Icon(
                                                imageVector = dest.icon,
                                                contentDescription = dest.contentDescription,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = dest.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(0.1f))
                            destinations.forEach { dest ->
                                val isSelected = selectedTab == dest.index
                                NavigationRailItem(
                                    selected = isSelected,
                                    onClick = { selectedTab = dest.index },
                                    icon = {
                                        Icon(
                                            imageVector = dest.icon,
                                            contentDescription = dest.contentDescription,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                        ) {
                            when (selectedTab) {
                                0 -> HomeScreen(
                                    currentUserId = uid,
                                    userProfile = profile,
                                    requestsState = requestsState,
                                    userLat = userLat,
                                    userLon = userLon,
                                    userAccuracy = userAccuracy,
                                    userAddressSnippet = userAddressSnippet,
                                    repository = repository,
                                    isAdmin = isAdmin,
                                    isSuperAdmin = isSuperAdmin,
                                    onOpenAdmin = { selectedTab = 3 },
                                    onOpenCommunity = { selectedTab = 4 },
                                    onRetryRequests = { requestsRetryKey += 1 },
                                    onNavigateToCreateRequest = { selectedTab = 1 },
                                    onOpenProfile = { showProfileDialog = true },
                                    onEnableLocationClicked = {
                                        if (!GeoUtils.isLocationServiceEnabled(context)) {
                                            Toast.makeText(
                                                context,
                                                "অনুগ্রহ করে ডিভাইসের জিপিএস চালু করুন।",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            LocationHelper.openLocationSettings(context)
                                        } else {
                                            requiredPermissionsLauncher.launch(permissionList)
                                        }
                                    },
                                    onRefreshLocation = {
                                        refreshUserLocation()
                                        Toast.makeText(
                                            context,
                                            "জিপিএস অবস্থান রিফ্রেশ করা হচ্ছে...",
                                            Toast.LENGTH_SHORT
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

                                3 -> if (isAdmin) {
                                    AdminControlScreen(
                                        repository = repository,
                                        onBack = { selectedTab = 0 }
                                    )
                                } else {
                                    LaunchedEffect(Unit) { selectedTab = 0 }
                                }

                                4 -> SocialMediaScreen(
                                    currentUserId = uid,
                                    currentEmail = currentEmail,
                                    userProfile = profile,
                                    repository = repository,
                                    onReturnToBloodHome = { selectedTab = 0 },
                                    createPostRequested = socialCreatePostRequested,
                                    onCreatePostRequestConsumed = { socialCreatePostRequested = false }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showProfileDialog) {
            DonorProfileDialog(
                currentProfile = profile,
                onSaveProfile = { updated -> repository.saveUserProfile(updated) },
                onSignOut = {
                    scope.launch {
                        withContext(NonCancellable) {
                            try {
                                credentialManager.clearCredentialState(ClearCredentialStateRequest())
                            } catch (_: Exception) {
                            }
                            auth.signOut()
                        }
                    }
                },
                onDismiss = { showProfileDialog = false }
            )
        }

        activeEmergencyAlert?.let { alertReq ->
            EmergencyAlertPopupDialog(
                request = alertReq,
                distanceKm = alertDistanceKm,
                onDismiss = { activeEmergencyAlert = null }
            )
        }

        val activeUpdate = updateConfig
        if (activeUpdate != null &&
            activeUpdate.latestVersionCode > BuildConfig.VERSION_CODE &&
            (activeUpdate.forceUpdate || dismissedUpdateVersion != activeUpdate.latestVersionCode)
        ) {
            InAppUpdateDialog(
                config = activeUpdate,
                onDismiss = {
                    if (!activeUpdate.forceUpdate) {
                        dismissedUpdateVersion = activeUpdate.latestVersionCode
                    }
                }
            )
        }
    }
}
