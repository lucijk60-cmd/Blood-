package com.example.ui.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.BloodRequest
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import com.example.util.GeoUtils
import com.example.util.WhatsAppHelper
import com.example.data.model.HomeBannerConfig
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    currentUserId: String,
    userProfile: UserProfile?,
    requests: List<BloodRequest>,
    userLat: Double?,
    userLon: Double?,
    userAccuracy: Float? = null,
    userAddressSnippet: String? = null,
    repository: BloodAlertRepository,
    onNavigateToCreateRequest: () -> Unit,
    onOpenProfile: () -> Unit,
    onEnableLocationClicked: () -> Unit,
    onRefreshLocation: () -> Unit = {},
    onTriggerTestAlert: () -> Unit = {},
    isAdmin: Boolean = false,
    isSuperAdmin: Boolean = false,
    onOpenAdmin: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedFilterIndex by remember { mutableStateOf(0) }
    val filterTabs = listOf("সকল আবেদন", "কাছাকাছি (১০ কিমি)", "৩০ কিমির মধ্যে", "আমার রক্তের গ্রুপ")
    val homeBanner by repository.observeHomeBanner().collectAsState(initial = null)

    // Check notification permission state
    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    var canDrawOverlays by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Settings.canDrawOverlays(context)
            } else {
                true
            }
        )
    }

    // Automatically sort requests by closest distance first when GPS is available
    val sortedByDistance = remember(requests, userLat, userLon) {
        if (userLat != null && userLon != null) {
            requests.sortedBy { req ->
                if (req.latitude != null && req.longitude != null) {
                    GeoUtils.calculateDistanceKm(userLat, userLon, req.latitude, req.longitude)
                } else {
                    Double.MAX_VALUE
                }
            }
        } else {
            requests
        }
    }

    // Filtered requests list with smart distance chips
    val filteredRequests = remember(sortedByDistance, selectedFilterIndex, userLat, userLon, userProfile) {
        when (selectedFilterIndex) {
            1 -> {
                // Within 10 km
                if (userLat != null && userLon != null) {
                    sortedByDistance.filter { req ->
                        if (req.latitude != null && req.longitude != null) {
                            val dist = GeoUtils.calculateDistanceKm(
                                userLat, userLon, req.latitude, req.longitude
                            )
                            dist <= 10.0
                        } else false
                    }
                } else sortedByDistance
            }
            2 -> {
                // Within 30 km
                if (userLat != null && userLon != null) {
                    sortedByDistance.filter { req ->
                        if (req.latitude != null && req.longitude != null) {
                            val dist = GeoUtils.calculateDistanceKm(
                                userLat, userLon, req.latitude, req.longitude
                            )
                            dist <= GeoUtils.ALERT_RADIUS_KM
                        } else false
                    }
                } else sortedByDistance
            }
            3 -> {
                // Matching donor blood group
                val myGroup = userProfile?.bloodGroup.orEmpty()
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
            .background(Color(0xFFFBFBFB)),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // App Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFEBEE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.blood_donor_icon_1791988947838),
                            contentDescription = "ব্লাড ডোনার অ্যালার্ট",
                            modifier = Modifier.size(32.dp).clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "ব্লাড ডোনার অ্যালার্ট",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828)
                        )
                        Text(
                            text = if (userProfile?.isAvailableDonor == true) "রক্তদাতা সক্রিয় [${userProfile.bloodGroup}]" else "জরুরি রক্তের সেবা",
                            fontSize = 11.sp,
                            color = Color(0xFF666666)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (isSuperAdmin) Color(0xFFE8F5E9) else Color(0xFFFFEBEE))
                                .testTag("open_admin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "অ্যাডমিন প্যানেল",
                                tint = if (isSuperAdmin) Color(0xFF2E7D32) else Color(0xFFC62828)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }

                    // Profile button
                    IconButton(
                        onClick = onOpenProfile,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF5F5F5))
                            .testTag("open_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "প্রোফাইল",
                            tint = Color(0xFFC62828)
                        )
                    }
                }
            }
            HorizontalDivider(color = Color(0xFFEEEEEE), thickness = 1.dp)
        }

        // Admin Quick Banner (If Admin / Super Admin)
        if (isAdmin) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable { onOpenAdmin() },
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSuperAdmin) Color(0xFFE8F5E9) else Color(0xFFEDE7F6)
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isSuperAdmin) Color(0xFFA5D6A7) else Color(0xFFD1C4E9)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = if (isSuperAdmin) Color(0xFF2E7D32) else Color(0xFF512DA8),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSuperAdmin) "👑 সুপার অ্যাডমিন কন্ট্রোল প্যানেল" else "🛡️ অ্যাডমিন ড্যাশবোর্ড",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSuperAdmin) Color(0xFF1B5E20) else Color(0xFF311B92)
                            )
                        }
                        Text(
                            text = "প্রবেশ ➔",
                            fontSize = 12.sp,
                            color = if (isSuperAdmin) Color(0xFF2E7D32) else Color(0xFF512DA8),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // 1. One Prominent Button: “জরুরি রক্তের আবেদন করুন”
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Button(
                    onClick = onNavigateToCreateRequest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("prominent_request_blood_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFC62828),
                        contentColor = Color.White
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Emergency,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "জরুরি রক্তের আবেদন করুন",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Notification & Location Permission Status Banner
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Blood Request Notification Status Banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (hasNotificationPermission) Color(0xFFF0FDF4) else Color(0xFFFEF2F2)
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (hasNotificationPermission) Color(0xFFBBF7D0) else Color(0xFFFECACA)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (hasNotificationPermission) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = if (hasNotificationPermission) Color(0xFF16A34A) else Color(0xFFDC2626),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (hasNotificationPermission) "নোটিফিকেশন ও WhatsApp কানেক্ট সক্রিয় 🔔" else "নোটিফিকেশন অনুমতি প্রয়োজন",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (hasNotificationPermission) Color(0xFF15803D) else Color(0xFF991B1B)
                                )
                                Text(
                                    text = if (hasNotificationPermission) "রক্তের আবেদন হওয়া মাত্রই নোটিফিকেশন আসবে এবং সরাসরি WhatsApp কানেক্ট হবে" else "আবেদনের নোটিফিকেশন ও সরাসরি WhatsApp অ্যাকশন পেতে অনুমতি দিন",
                                    fontSize = 11.sp,
                                    color = if (hasNotificationPermission) Color(0xFF166534) else Color(0xFF7F1D1D)
                                )
                            }
                        }

                        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("অনুমতি দিন", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }


                // Enhanced Real-Time Location status banner
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (userLat != null) Color(0xFFF1F8E9) else Color(0xFFFAFAFA)
                    ),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (userLat != null) Color(0xFFA5D6A7) else Color(0xFFE0E0E0)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (userLat != null) Icons.Default.LocationOn else Icons.Default.LocationOff,
                                contentDescription = null,
                                tint = if (userLat != null) Color(0xFF2E7D32) else Color(0xFF757575),
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (userLat != null) {
                                        "লাইভ জিপিএস সক্রিয় 🟢 ${GeoUtils.formatAccuracyBengali(userAccuracy)}"
                                    } else {
                                        "জিপিএস অবস্থান সক্রিয় করুন 📍"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (userLat != null) Color(0xFF1B5E20) else Color(0xFF333333)
                                )
                                Text(
                                    text = if (userLat != null) {
                                        if (!userAddressSnippet.isNullOrBlank()) "📍 আপনার এলাকা: $userAddressSnippet" else "নিকটস্থ আবেদনগুলো দূরত্বের ভিত্তিতে সাজানো হয়েছে"
                                    } else {
                                        "নিকটবর্তী রক্তের আবেদন ও সঠিক দূরত্বের জন্য লোকেশন চালু করুন"
                                    },
                                    fontSize = 11.sp,
                                    color = Color(0xFF555555),
                                    maxLines = 1
                                )
                            }
                        }

                        if (userLat != null) {
                            OutlinedButton(
                                onClick = onRefreshLocation,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("রিফ্রেশ", fontSize = 11.sp)
                            }
                        } else {
                            Button(
                                onClick = onEnableLocationClicked,
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("লোকেশন চালু", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Dynamic Promotional & Awareness Hero Banner (Customizable from Admin Panel)
        if (homeBanner?.isVisible != false) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                            val clickUrl = homeBanner?.clickActionUrl
                            if (!clickUrl.isNullOrBlank()) {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clickUrl))
                                    context.startActivity(intent)
                                } catch (_: Exception) {}
                            } else {
                                onNavigateToCreateRequest()
                            }
                        }
                        .testTag("home_hero_banner_card"),
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(165.dp)) {
                        val bannerImgUrl = homeBanner?.imageUrl
                        if (!bannerImgUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = bannerImgUrl,
                                contentDescription = homeBanner?.title ?: "রক্তদান ব্যানার",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                placeholder = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                                error = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628)
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                                contentDescription = "রক্তদান ব্যানার",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }

                        // Gradient Shadow Overlay
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color(0x33000000),
                                            Color(0xDD000000)
                                        ),
                                        startY = 60f
                                    )
                                )
                        )

                        // Title & Subtitle
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            val title = homeBanner?.title?.ifBlank { null } ?: "জরুরি রক্তদানে এগিয়ে আসুন ❤️"
                            val subtitle = homeBanner?.subtitle?.ifBlank { null } ?: "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন"

                            Text(
                                text = title,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                fontSize = 11.sp,
                                color = Color(0xFFF1F5F9),
                                maxLines = 2
                            )
                        }

                        // Admin Edit Badge (if user is admin)
                        if (isAdmin) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xCC000000))
                                    .clickable { onOpenAdmin() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "✏️ ব্যানার এডিট",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section Title & Filter Tabs
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "সক্রিয় রক্তের আবেদন (${GeoUtils.toBengaliNumber(filteredRequests.size)})",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF222222)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filterTabs.indices.toList()) { index ->
                        val isSelected = selectedFilterIndex == index
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) Color(0xFFC62828) else Color(0xFFEEEEEE))
                                .clickable { selectedFilterIndex = index }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filterTabs[index],
                                color = if (isSelected) Color.White else Color(0xFF444444),
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Requests List Items
        if (filteredRequests.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp, horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEEEEEE)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF9E9E9E),
                                modifier = Modifier.size(36.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "বর্তমানে কোনো সক্রিয় আবেদন নেই।",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF666666),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "জরুরি রক্তের প্রয়োজন হলে উপরের লাল বাটনে ট্যাপ করে নতুন আবেদন তৈরি করুন।",
                            fontSize = 12.sp,
                            color = Color(0xFF888888),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        } else {
            items(filteredRequests, key = { it.requestId }) { request ->
                val distanceKm = remember(userLat, userLon, request.latitude, request.longitude) {
                    if (userLat != null && userLon != null && request.latitude != null && request.longitude != null) {
                        GeoUtils.calculateDistanceKm(
                            userLat, userLon, request.latitude, request.longitude
                        )
                    } else null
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
                        }
                    },
                    onCancelRequest = {
                        scope.launch {
                            repository.updateRequestStatus(request.requestId, "CANCELLED")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun BloodRequestCard(
    request: BloodRequest,
    distanceKm: Double?,
    isCreator: Boolean,
    onWhatsAppClick: () -> Unit,
    onMarkFulfilled: () -> Unit,
    onCancelRequest: () -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Blood Group Badge
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFC62828)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = request.bloodGroup,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = request.patientName,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )
                        Text(
                            text = "${GeoUtils.toBengaliNumber(request.bagsCount)} ব্যাগ রক্ত প্রয়োজন",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFC62828)
                        )
                    }
                }

                // Categorized Distance Badge
                if (distanceKm != null) {
                    val (badgeBg, badgeFg, labelPrefix) = when {
                        distanceKm <= 1.0 -> Triple(Color(0xFFE8F5E9), Color(0xFF1B5E20), "🏃 খুব কাছে")
                        distanceKm <= 10.0 -> Triple(Color(0xFFE0F2F1), Color(0xFF00695C), "🚗 নিকটবর্তী")
                        distanceKm <= 30.0 -> Triple(Color(0xFFFFF3E0), Color(0xFFE65100), "📍 ৩০ কিমির মধ্যে")
                        else -> Triple(Color(0xFFF5F5F5), Color(0xFF616161), "🌍 দূরে")
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeBg)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "$labelPrefix (${GeoUtils.formatDistanceBengali(distanceKm)})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg
                        )
                    }
                }
            }

            if (!request.reason.isNullOrBlank() || !request.locationName.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF9F9F9), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    if (!request.locationName.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = Color(0xFF757575),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = request.locationName,
                                fontSize = 12.sp,
                                color = Color(0xFF444444)
                            )
                        }
                    }
                    if (!request.reason.isNullOrBlank()) {
                        Text(
                            text = "কারণ: ${request.reason}",
                            fontSize = 12.sp,
                            color = Color(0xFF666666),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // WhatsApp Contact Button
                Button(
                    onClick = onWhatsAppClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("whatsapp_button_${request.requestId}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF25D366),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "WhatsApp",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Google Maps Directions Button (if coordinates present)
                if (request.latitude != null && request.longitude != null) {
                    OutlinedButton(
                        onClick = {
                            GeoUtils.openGoogleMapsDirections(
                                context = context,
                                lat = request.latitude,
                                lon = request.longitude,
                                label = "${request.patientName} (${request.bloodGroup} রক্ত প্রয়োজন)"
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Directions,
                            contentDescription = "ম্যাপে পথনির্দেশ",
                            modifier = Modifier.size(16.dp),
                            tint = Color(0xFF1976D2)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("ম্যাপ", fontSize = 12.sp, color = Color(0xFF1976D2), fontWeight = FontWeight.Bold)
                    }
                }

                // If user is creator: mark fulfilled or cancel
                if (isCreator) {
                    OutlinedButton(
                        onClick = onMarkFulfilled,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("সম্পন্ন", fontSize = 12.sp, color = Color(0xFF2E7D32))
                    }
                    OutlinedButton(
                        onClick = onCancelRequest,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("বাতিল", fontSize = 12.sp, color = Color(0xFFC62828))
                    }
                }
            }
        }
    }
}
