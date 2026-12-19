package com.example.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Emergency
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BloodRequest
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import com.example.data.repository.RequestsFeedState
import com.example.data.repository.SocialFeedState
import com.example.ui.components.SemanticStatusBadge
import com.example.ui.theme.LocalAppSemanticColors
import com.example.util.GeoUtils
import com.example.util.EmergencyNotificationHelper
import com.example.util.EmergencyNotificationResult
import com.example.util.SafeUrlValidator
import com.example.util.WhatsAppHelper
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    requestsState: RequestsFeedState,
    userLat: Double?,
    userLon: Double?,
    userAccuracy: Float? = null,
    userAddressSnippet: String? = null,
    repository: BloodAlertRepository,
    onNavigateToCreateRequest: () -> Unit,
    onOpenProfile: () -> Unit,
    onEnableLocationClicked: () -> Unit,
    onRefreshLocation: () -> Unit = {},
    isAdmin: Boolean = false,
    isSuperAdmin: Boolean = false,
    onOpenAdmin: () -> Unit = {},
    onOpenCommunity: () -> Unit = {},
    onRetryRequests: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current

    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    val filterTabs = listOf("সকল আবেদন", "কাছাকাছি (১০ কিমি)", "৩০ কিমির মধ্যে", "আমার রক্তের গ্রুপ")
    val homeBanner by repository.observeHomeBanner().collectAsState(initial = null)
    val communityFeedFlow = remember(repository) { repository.observeSocialPostsState() }
    val communityFeed by communityFeedFlow
        .collectAsState(initial = SocialFeedState.Loading)

    fun checkNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    var hasNotificationPermission by remember { mutableStateOf(checkNotificationPermission()) }
    var isLocationServiceOn by remember { mutableStateOf(GeoUtils.isLocationServiceEnabled(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasNotificationPermission = checkNotificationPermission()
        isLocationServiceOn = GeoUtils.isLocationServiceEnabled(context)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    val rawRequests: List<BloodRequest> = when (requestsState) {
        is RequestsFeedState.Ready -> requestsState.requests
        else -> emptyList()
    }

    val sortedByDistance = remember(rawRequests, userLat, userLon) {
        if (userLat != null && userLon != null) {
            rawRequests.sortedBy { req ->
                if (req.latitude != null && req.longitude != null) {
                    GeoUtils.calculateDistanceKm(userLat, userLon, req.latitude, req.longitude)
                } else {
                    Double.MAX_VALUE
                }
            }
        } else {
            rawRequests
        }
    }

    val filteredRequests = remember(sortedByDistance, selectedFilterIndex, userLat, userLon, userProfile) {
        when (selectedFilterIndex) {
            1 -> {
                if (userLat != null && userLon != null) {
                    sortedByDistance.filter { req ->
                        req.latitude != null && req.longitude != null &&
                            GeoUtils.calculateDistanceKm(userLat, userLon, req.latitude, req.longitude) <= 10.0
                    }
                } else {
                    sortedByDistance
                }
            }
            2 -> {
                if (userLat != null && userLon != null) {
                    sortedByDistance.filter { req ->
                        req.latitude != null && req.longitude != null &&
                            GeoUtils.calculateDistanceKm(userLat, userLon, req.latitude, req.longitude) <= GeoUtils.ALERT_RADIUS_KM
                    }
                } else {
                    sortedByDistance
                }
            }
            3 -> {
                val myGroup = userProfile?.bloodGroup ?: "O+"
                sortedByDistance.filter { req ->
                    GeoUtils.isBloodCompatible(myGroup, req.bloodGroup)
                }
            }
            else -> sortedByDistance
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Clinical Header
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.blood_donor_icon_1791988947838),
                                contentDescription = "ব্লাড ডোনার অ্যালার্ট",
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "ব্লাড ডোনার অ্যালার্ট",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (userProfile?.isAvailableDonor == true) {
                                    "সক্রিয় রক্তদাতা (${userProfile.bloodGroup})"
                                } else {
                                    "জরুরি রক্তদাতা সমন্বয় সেবা"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isAdmin) {
                            IconButton(
                                onClick = onOpenAdmin,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSuperAdmin) semantic.successContainer else semantic.infoContainer
                                    )
                                    .testTag("open_admin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AdminPanelSettings,
                                    contentDescription = if (isSuperAdmin) "সুপার অ্যাডমিন প্যানেল" else "অ্যাডমিন প্যানেল",
                                    tint = if (isSuperAdmin) semantic.onSuccessContainer else semantic.onInfoContainer
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(semantic.subtleSurface)
                                .testTag("open_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = "রক্তদাতার প্রোফাইল",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }

        // Primary CTA
        item {
            Button(
                onClick = onNavigateToCreateRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .heightIn(min = 56.dp)
                    .testTag("prominent_request_blood_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Emergency,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "জরুরি রক্তের আবেদন করুন",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Notification & GPS Readiness Monitors
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val notificationAvailability = EmergencyNotificationHelper.notificationAvailability(context)
                val notificationsReady = notificationAvailability == EmergencyNotificationResult.READY_TO_POST &&
                    (userProfile?.notificationsEnabled != false)
                StatusMonitorCard(
                    icon = if (notificationsReady) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    title = when {
                        notificationAvailability == EmergencyNotificationResult.PERMISSION_DENIED -> "নোটিফিকেশন অনুমতি প্রয়োজন"
                        notificationAvailability == EmergencyNotificationResult.APP_NOTIFICATIONS_DISABLED -> "অ্যাপ নোটিফিকেশন বন্ধ"
                        notificationAvailability == EmergencyNotificationResult.CHANNEL_DISABLED -> "জরুরি অ্যালার্ট চ্যানেল বন্ধ"
                        userProfile?.notificationsEnabled == false -> "নোটিফিকেশন সাময়িক বন্ধ"
                        else -> "জরুরি অ্যালার্ট ও WhatsApp সক্রিয়"
                    },
                    subtitle = when {
                        notificationAvailability == EmergencyNotificationResult.PERMISSION_DENIED -> "জরুরি রক্তের অ্যালার্ট পেতে Android অনুমতি দিন"
                        notificationAvailability == EmergencyNotificationResult.APP_NOTIFICATIONS_DISABLED -> "Android সেটিংসে Blood Donor Alert-এর নোটিফিকেশন চালু করুন"
                        notificationAvailability == EmergencyNotificationResult.CHANNEL_DISABLED -> "Android সেটিংসে জরুরি রক্তের অ্যালার্ট চ্যানেল চালু করুন"
                        userProfile?.notificationsEnabled == false -> "প্রোফাইল থেকে পুশ নোটিফিকেশন পুনরায় চালু করুন"
                        else -> "ম্যাচিং আবেদন তৈরি হলেই সাথে সাথে সতর্কবার্তা পাবেন"
                    },
                    isPositive = notificationsReady,
                    actionLabel = when {
                        notificationAvailability == EmergencyNotificationResult.PERMISSION_DENIED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> "অনুমতি দিন"
                        notificationAvailability == EmergencyNotificationResult.APP_NOTIFICATIONS_DISABLED ||
                            notificationAvailability == EmergencyNotificationResult.CHANNEL_DISABLED -> "সেটিংস খুলুন"
                        userProfile?.notificationsEnabled == false -> "চালু করুন"
                        else -> null
                    },
                    onActionClick = {
                        if (notificationAvailability == EmergencyNotificationResult.PERMISSION_DENIED && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (notificationAvailability == EmergencyNotificationResult.APP_NOTIFICATIONS_DISABLED ||
                            notificationAvailability == EmergencyNotificationResult.CHANNEL_DISABLED
                        ) {
                            val settingsIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                notificationAvailability == EmergencyNotificationResult.CHANNEL_DISABLED
                            ) {
                                Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    .putExtra(Settings.EXTRA_CHANNEL_ID, EmergencyNotificationHelper.CHANNEL_ID)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            } else {
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                            }
                            context.startActivity(settingsIntent)
                        } else {
                            onOpenProfile()
                        }
                    }
                )

                val gpsReady = isLocationServiceOn && userLat != null && userLon != null
                StatusMonitorCard(
                    icon = if (gpsReady) Icons.Rounded.LocationOn else Icons.Rounded.LocationOff,
                    title = if (gpsReady) {
                        "লাইভ জিপিএস সক্রিয় (${GeoUtils.formatAccuracyBengali(userAccuracy)})"
                    } else {
                        "জিপিএস অবস্থান সক্রিয় করুন"
                    },
                    subtitle = if (gpsReady) {
                        if (!userAddressSnippet.isNullOrBlank()) {
                            "বর্তমান এলাকা: $userAddressSnippet"
                        } else {
                            "নিকটস্থ আবেদনগুলো দূরত্বের ক্রমানুসারে সাজানো হয়েছে"
                        }
                    } else {
                        "নিকটবর্তী ৩০ কিমির রক্তের আবেদন দেখতে লোকেশন চালু করুন"
                    },
                    isPositive = gpsReady,
                    actionLabel = if (gpsReady) "রিফ্রেশ" else "চালু করুন",
                    isOutlineAction = gpsReady,
                    onActionClick = {
                        if (gpsReady) onRefreshLocation() else onEnableLocationClicked()
                    }
                )
            }
        }

        // Dynamic Hero Banner (Admin Controlled)
        if (homeBanner?.isVisible != false) {
            item {
                HomeHeroBannerCard(
                    homeBanner = homeBanner,
                    isAdmin = isAdmin,
                    onOpenAdmin = onOpenAdmin,
                    onNavigateToCreateRequest = onNavigateToCreateRequest,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        item {
            HomeCommunityPreviewCard(
                feedState = communityFeed,
                onOpenCommunity = onOpenCommunity
            )
        }

        // Feed Section Header + Filter Chips
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "সক্রিয় রক্তের আবেদন",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (requestsState is RequestsFeedState.Ready) {
                        SemanticStatusBadge(
                            text = "${GeoUtils.toBengaliNumber(filteredRequests.size)} টি",
                            icon = Icons.Rounded.Emergency,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filterTabs.indices.toList()) { index ->
                        val selected = selectedFilterIndex == index
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilterIndex = index },
                            label = {
                                Text(
                                    text = filterTabs[index],
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        // Feed States: Loading / Error / Empty / Filtered Empty / Data
        when (requestsState) {
            is RequestsFeedState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "সক্রিয় আবেদনগুলো লোড হচ্ছে...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is RequestsFeedState.Error -> {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = semantic.dangerContainer,
                        border = BorderStroke(1.dp, semantic.dangerBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = semantic.onDangerContainer,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "আবেদন লোড করা যায়নি",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.onDangerContainer
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = requestsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = onRetryRequests,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("আবার চেষ্টা করুন")
                            }
                        }
                    }
                }
            }

            is RequestsFeedState.Ready -> {
                if (filteredRequests.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, semantic.cardBorder)
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(semantic.subtleSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = if (rawRequests.isEmpty()) {
                                        "বর্তমানে কোনো সক্রিয় আবেদন নেই"
                                    } else {
                                        "নির্বাচিত ফিল্টারে কোনো আবেদন পাওয়া যায়নি"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (rawRequests.isEmpty()) {
                                        "জরুরি রক্তের প্রয়োজন হলে উপরের লাল বাটনে ট্যাপ করে নতুন আবেদন তৈরি করুন।"
                                    } else {
                                        "অন্যান্য দূরত্ব বা রক্তের গ্রুপের আবেদন দেখতে ফিল্টার পরিবর্তন করুন।"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                if (selectedFilterIndex != 0) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    OutlinedButton(
                                        onClick = { selectedFilterIndex = 0 },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("সকল আবেদন দেখুন")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredRequests, key = { it.requestId }) { request ->
                        val distanceKm = remember(userLat, userLon, request.latitude, request.longitude) {
                            if (userLat != null && userLon != null &&
                                request.latitude != null && request.longitude != null
                            ) {
                                GeoUtils.calculateDistanceKm(
                                    userLat,
                                    userLon,
                                    request.latitude,
                                    request.longitude
                                )
                            } else {
                                null
                            }
                        }

                        BloodRequestCard(
                            request = request,
                            distanceKm = distanceKm,
                            isCreator = request.userId == currentUserId,
                            onWhatsAppClick = {
                                WhatsAppHelper.openWhatsAppChat(
                                    context = context,
                                    rawNumber = request.whatsappNumber,
                                    patientName = request.patientName,
                                    bloodGroup = request.bloodGroup,
                                    bagsCount = request.bagsCount
                                )
                            },
                            onMarkFulfilled = {
                                scope.launch {
                                    repository.updateRequestStatus(request.requestId, "FULFILLED")
                                        .onSuccess {
                                            Toast.makeText(context, "আবেদনটি সম্পন্ন হিসেবে চিহ্নিত হয়েছে।", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "আপডেট করা যায়নি: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            onCancelRequest = {
                                scope.launch {
                                    repository.updateRequestStatus(request.requestId, "CANCELLED")
                                        .onSuccess {
                                            Toast.makeText(context, "আবেদনটি বাতিল করা হয়েছে।", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure {
                                            Toast.makeText(context, "বাতিল করা যায়নি: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                        }
                                }
                            },
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCommunityPreviewCard(
    feedState: SocialFeedState,
    onOpenCommunity: () -> Unit
) {
    val semantic = LocalAppSemanticColors.current
    val latestPost = (feedState as? SocialFeedState.Ready)?.posts?.firstOrNull()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("home_community_preview"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.cardBorder),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "রক্তদাতা কমিউনিটি",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "রক্তের আবেদন ও দাতাদের গল্প—এক জায়গায়",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                TextButton(
                    onClick = onOpenCommunity,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("home_open_community_button")
                ) {
                    Text("সব দেখুন")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(modifier = Modifier.height(12.dp))

            when (feedState) {
                SocialFeedState.Loading -> Text(
                    text = "সাম্প্রতিক কমিউনিটি আপডেট খোঁজা হচ্ছে…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                is SocialFeedState.Error -> Text(
                    text = "কমিউনিটি আপডেট এখন দেখা যাচ্ছে না। কমিউনিটি খুলে আবার চেষ্টা করুন।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                is SocialFeedState.Ready -> {
                    if (latestPost == null) {
                        Text(
                            text = "এখনও কোনো পোস্ট নেই। রক্তদানের অভিজ্ঞতা বা সচেতনতামূলক বার্তা শেয়ার করুন।",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = latestPost.authorName.ifBlank { "রক্তদাতা" },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (latestPost.caption.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = latestPost.caption,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val imageUrl = latestPost.imageUrl?.trim()
                        if (!imageUrl.isNullOrBlank() &&
                            SafeUrlValidator.isValidHttpUrl(imageUrl, allowBlank = false)
                        ) {
                            Spacer(modifier = Modifier.height(10.dp))
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = "কমিউনিটির সাম্প্রতিক পোস্টের ছবি",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 190.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(onClick = onOpenCommunity),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }
            }
        }
    }
}
