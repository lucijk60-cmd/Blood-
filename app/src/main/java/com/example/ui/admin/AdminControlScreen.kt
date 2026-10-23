package com.example.ui.admin

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.foundation.Image
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.HomeBannerConfig
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AdminUser
import com.example.data.model.BloodRequest
import com.example.data.repository.BloodAlertRepository
import com.example.util.EmergencyNotificationHelper
import com.example.util.GeoUtils
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminControlScreen(
    repository: BloodAlertRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = FirebaseAuth.getInstance()
    val currentEmail = auth.currentUser?.email ?: ""
    val isSuperAdmin = AdminUser.isSuperAdmin(currentEmail)

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = if (isSuperAdmin) {
        listOf("ব্যানার পরিবর্তন 🖼️", "অ্যাডমিন তালিকা 👥", "আবেদন পরিচালনা 📋", "ডোনার ডিরেক্টরি 🩸")
    } else {
        listOf("ব্যানার পরিবর্তন 🖼️", "অ্যানালিটিক্স ও আবেদন 📋", "ডোনার ডিরেক্টরি 🩸")
    }

    val adminsList by repository.observeAdmins().collectAsState(initial = emptyList())
    val activeRequests by repository.observeActiveRequests().collectAsState(initial = emptyList())
    val allDonors by repository.observeAllDonors().collectAsState(initial = emptyList())

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isSuperAdmin) "সুপার অ্যাডমিন ড্যাশবোর্ড 👑" else "অ্যাডমিন কন্ট্রোল প্যানেল 🛡️",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E293B)
                        )
                        Text(
                            text = currentEmail,
                            fontSize = 11.sp,
                            color = if (isSuperAdmin) Color(0xFF2E7D32) else Color(0xFF64748B)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        EmergencyNotificationHelper.sendTestNotification(context)
                        Toast.makeText(context, "টেস্ট নোটিফিকেশন পাঠানো হয়েছে!", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(
                            imageVector = Icons.Default.Emergency,
                            contentDescription = "টেস্ট নোটিফিকেশন",
                            tint = Color(0xFFC62828)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(0xFFF8FAFC))
        ) {
            // Super Admin Special Protection Banner
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSuperAdmin) Color(0xFFE8F5E9) else Color(0xFFFEF3C7)
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isSuperAdmin) Color(0xFFA5D6A7) else Color(0xFFFDE68A)
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isSuperAdmin) Icons.Default.Security else Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (isSuperAdmin) Color(0xFF2E7D32) else Color(0xFFD97706),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isSuperAdmin)
                            "সুপার অ্যাডমিন ক্ষমতা সক্রিয়: আপনি মূল পাতার ব্যানার ছবি পরিবর্তন, অ্যাডমিন রদবদল ও সার্বিক ড্যাশবোর্ড পরিচালনা করতে পারবেন।"
                        else
                            "অ্যাডমিন মোড: আপনি মূল পাতার ব্যানার ছবি পরিবর্তন, সক্রিয় রক্তের আবেদন ও রক্তদাতাদের তালিকা পরিচালনা করতে পারেন।",
                        fontSize = 12.sp,
                        color = if (isSuperAdmin) Color(0xFF1B5E20) else Color(0xFF92400E),
                        lineHeight = 16.sp
                    )
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTabIndex) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = { Text(title, fontSize = 11.sp, fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal) }
                    )
                }
            }

            if (isSuperAdmin) {
                when (selectedTabIndex) {
                    0 -> BannerManagementTab(
                        repository = repository,
                        currentEmail = currentEmail
                    )
                    1 -> AdminManagementTab(
                        repository = repository,
                        admins = adminsList,
                        currentEmail = currentEmail,
                        isSuperAdmin = isSuperAdmin
                    )
                    2 -> ManageRequestsTab(
                        repository = repository,
                        requests = activeRequests
                    )
                    3 -> DonorsDirectoryTab(donors = allDonors)
                }
            } else {
                when (selectedTabIndex) {
                    0 -> BannerManagementTab(
                        repository = repository,
                        currentEmail = currentEmail
                    )
                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("📊 অ্যাডমিন অ্যানালিটিক্স", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color(0xFF1E293B))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("• সক্রিয় রক্তের আবেদন: ${GeoUtils.toBengaliNumber(activeRequests.size)} টি", fontSize = 14.sp, color = Color(0xFF334155))
                                    Text("• মোট নিবন্ধিত রক্তদাতা: ${GeoUtils.toBengaliNumber(allDonors.size)} জন", fontSize = 14.sp, color = Color(0xFF334155))
                                }
                            }
                            ManageRequestsTab(
                                repository = repository,
                                requests = activeRequests
                            )
                        }
                    }
                    2 -> DonorsDirectoryTab(donors = allDonors)
                }
            }
        }
    }
}

/**
 * Tab: Home Banner Management & Image Changer
 */
@Composable
private fun BannerManagementTab(
    repository: BloodAlertRepository,
    currentEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bannerConfig by repository.observeHomeBanner().collectAsState(initial = null)

    var imageUrlInput by remember(bannerConfig) {
        mutableStateOf(bannerConfig?.imageUrl ?: "")
    }
    var titleInput by remember(bannerConfig) {
        mutableStateOf(bannerConfig?.title ?: "জরুরি রক্তদানে এগিয়ে আসুন ❤️")
    }
    var subtitleInput by remember(bannerConfig) {
        mutableStateOf(bannerConfig?.subtitle ?: "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন")
    }
    var clickUrlInput by remember(bannerConfig) {
        mutableStateOf(bannerConfig?.clickActionUrl ?: "")
    }
    var isVisibleInput by remember(bannerConfig) {
        mutableStateOf(bannerConfig?.isVisible ?: true)
    }
    var isSaving by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Image, contentDescription = null, tint = Color(0xFFC62828))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("মূল পাতার ব্যানার পরিবর্তন ও পিকচার কন্ট্রোল", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "এখান থেকে যেকোনো ছবির লিঙ্ক (URL) দিলে অথবা নিচের রেডিমেড পিকচার বাটন চাপলে অ্যাপের মূল পাতার ব্যানারটি সাথে সাথে বদলে যাবে।",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        lineHeight = 16.sp
                    )
                }
            }
        }

        // Live Preview of Banner
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("লাইভ প্রিভিউ (অ্যাপে যেমন দেখাবে):", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569))
                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                            if (imageUrlInput.isNotBlank()) {
                                AsyncImage(
                                    model = imageUrlInput.trim(),
                                    contentDescription = "প্রিভিউ ব্যানার",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                                    error = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628)
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                                    contentDescription = "ডিফল্ট ব্যানার",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }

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
                                            startY = 50f
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = titleInput.ifBlank { "জরুরি রক্তদানে এগিয়ে আসুন ❤️" },
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitleInput.ifBlank { "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন" },
                                    fontSize = 11.sp,
                                    color = Color(0xFFF1F5F9),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Presets
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("১-ক্লিকে রেডিমেড ব্যানার ছবি সেট করুন:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))

                    Button(
                        onClick = {
                            imageUrlInput = ""
                            titleInput = "জরুরি রক্তদানে এগিয়ে আসুন ❤️"
                            subtitleInput = "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF8FAFC)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🎨 অ্যাপের ডিফল্ট রক্তদান আর্ট ব্যানার", color = Color(0xFF1E293B), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            imageUrlInput = "https://images.unsplash.com/photo-1615461066841-6116e61058f4?w=1200&q=80"
                            titleInput = "রক্তদান জীবনদান | জরুরি রক্তের সেবা 🩸"
                            subtitleInput = "নিকটস্থ রক্তদাতাদের সাথে দ্রুত যোগাযোগ করুন"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF8FAFC)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("🏥 হাসপাতাল ও রক্তদান সচেতনতা ছবি ১", color = Color(0xFF1E293B), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }

                    Button(
                        onClick = {
                            imageUrlInput = "https://images.unsplash.com/photo-1579154204601-01588f351e67?w=1200&q=80"
                            titleInput = "এক ফোঁটা রক্ত, হাজারো আশা ✨"
                            subtitleInput = "জরুরি প্রয়োজনে রক্ত দিতে প্রস্তুত থাকুন"
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF8FAFC)),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFCBD5E1)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("❤️ মুমূর্ষু রোগীর সেবায় রক্তদাতা ছবি ২", color = Color(0xFF1E293B), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Custom Inputs
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("কাস্টম ছবির লিঙ্ক ও শিরোনাম ফরম:", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))

                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("ছবির লিঙ্ক (Image URL)") },
                        placeholder = { Text("যেকোনো ছবির লিঙ্ক বা খালি রাখুন") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("ব্যানার শিরোনাম (Title)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = subtitleInput,
                        onValueChange = { subtitleInput = it },
                        label = { Text("বিস্তারিত বার্তা (Subtitle)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = clickUrlInput,
                        onValueChange = { clickUrlInput = it },
                        label = { Text("ক্লিক লিংক (ঐচ্ছিক - ওয়েবসাইট বা ফেসবুক লিঙ্ক)") },
                        placeholder = { Text("https://...") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("ব্যানার প্রদর্শন সক্রিয় রাখুন", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("বন্ধ রাখলে মূল পাতায় ব্যানার লুকিয়ে রাখা হবে", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                        Switch(
                            checked = isVisibleInput,
                            onCheckedChange = { isVisibleInput = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFC62828), checkedTrackColor = Color(0xFFFFCDD2))
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            isSaving = true
                            val config = HomeBannerConfig(
                                imageUrl = imageUrlInput.trim(),
                                title = titleInput.trim(),
                                subtitle = subtitleInput.trim(),
                                clickActionUrl = clickUrlInput.trim(),
                                isVisible = isVisibleInput,
                                updatedBy = currentEmail
                            )
                            scope.launch {
                                val res = repository.updateHomeBanner(config)
                                isSaving = false
                                res.onSuccess {
                                    Toast.makeText(context, "✅ ব্যানার সফলভাবে আপডেট করা হয়েছে!", Toast.LENGTH_LONG).show()
                                }.onFailure {
                                    Toast.makeText(context, "❌ ব্যানার আপডেট ব্যর্থ: ${it.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_banner_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("💾 ব্যানার সংরক্ষণ ও আপডেট করুন", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}


/**
 * Tab 2: Admin Management (Protected by Super Admin)
 */
@Composable
private fun AdminManagementTab(
    repository: BloodAlertRepository,
    admins: List<AdminUser>,
    currentEmail: String,
    isSuperAdmin: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var newAdminEmailInput by remember { mutableStateOf("") }
    var isAdding by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isSuperAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("নতুন অ্যাডমিন যোগ করুন ➕", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1E293B))
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = newAdminEmailInput,
                                onValueChange = { newAdminEmailInput = it },
                                placeholder = { Text("অ্যাডমিনের Gmail অ্যাড্রেস...") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newAdminEmailInput.isBlank() || !newAdminEmailInput.contains("@")) {
                                        Toast.makeText(context, "সঠিক ইমেইল অ্যাড্রেস লিখুন", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    isAdding = true
                                    scope.launch {
                                        val res = repository.addAdmin(newAdminEmailInput.trim(), currentEmail)
                                        isAdding = false
                                        res.onSuccess {
                                            Toast.makeText(context, "অ্যাডমিন সফলভাবে যোগ করা হয়েছে!", Toast.LENGTH_SHORT).show()
                                            newAdminEmailInput = ""
                                        }.onFailure {
                                            Toast.makeText(context, "ব্যর্থ: ${it.message}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                enabled = !isAdding,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(52.dp)
                            ) {
                                Text("যোগ করুন")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                "নিবন্ধিত অ্যাডমিনদের তালিকা (${admins.size}):",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF334155),
                modifier = Modifier.padding(vertical = 4.dp)
            )
        }

        items(admins, key = { it.email }) { admin ->
            val isThisSuperAdmin = AdminUser.isSuperAdmin(admin.email)

            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isThisSuperAdmin) Color(0xFFE8F5E9) else Color.White
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isThisSuperAdmin) Color(0xFFA5D6A7) else Color(0xFFE2E8F0)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = admin.email,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isThisSuperAdmin) Color(0xFF1B5E20) else Color(0xFF1E293B)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isThisSuperAdmin) "👑 সুপার অ্যাডমিন (অপরিবর্তনীয় ও সংরক্ষিত)" else "🛡️ সাধারণ অ্যাডমিন • যোগ করেছেন: ${admin.addedBy}",
                            fontSize = 11.sp,
                            color = if (isThisSuperAdmin) Color(0xFF2E7D32) else Color(0xFF64748B)
                        )
                    }

                    if (isThisSuperAdmin) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFC8E6C9))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("লকড 🔒", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
                        }
                    } else if (isSuperAdmin) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val res = repository.removeAdmin(admin.email, currentEmail)
                                    res.onSuccess {
                                        Toast.makeText(context, "${admin.email} অ্যাডমিন তালিকা থেকে অপসারিত হয়েছে।", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, "রিমুভ ব্যর্থ: ${it.message}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "রিমুভ", tint = Color(0xFFDC2626))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab 3: Emergency Requests Management
 */
@Composable
private fun ManageRequestsTab(
    repository: BloodAlertRepository,
    requests: List<BloodRequest>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("সকল সক্রিয় আবেদন (${requests.size}):", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
        }

        items(requests, key = { it.requestId }) { req ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${req.patientName} (${req.bloodGroup})",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFC62828)
                        )
                        Text(
                            text = "${GeoUtils.toBengaliNumber(req.bagsCount)} ব্যাগ",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1E293B)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = "স্থান: ${req.locationName ?: "অজ্ঞাত"}", fontSize = 12.sp, color = Color(0xFF64748B))
                    Text(text = "যোগাযোগ: ${req.whatsappNumber}", fontSize = 12.sp, color = Color(0xFF64748B))

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                EmergencyNotificationHelper.sendEmergencyAlertNotification(context, req, null)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("🚨 অ্যালার্ট পাঠান", fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                scope.launch {
                                    repository.updateRequestStatus(req.requestId, "FULFILLED")
                                    Toast.makeText(context, "আবেদনটি সম্পন্ন চিহ্নিত হয়েছে।", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2E7D32)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("✅ রক্ত পাওয়া গেছে", fontSize = 12.sp)
                        }

                        IconButton(
                            onClick = {
                                scope.launch {
                                    repository.deleteBloodRequest(req.requestId)
                                    Toast.makeText(context, "আবেদনটি মুছে ফেলা হয়েছে।", Toast.LENGTH_SHORT).show()
                                }
                            }
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "মুছে ফেলুন", tint = Color(0xFFEF4444))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tab 4: Registered Donors Directory
 */
@Composable
private fun DonorsDirectoryTab(donors: List<com.example.data.model.UserProfile>) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("মোট নিবন্ধিত রক্তদাতা (${donors.size}):", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
        }

        items(donors, key = { it.userId }) { donor ->
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFFEBEE)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = donor.bloodGroup, fontWeight = FontWeight.Bold, color = Color(0xFFC62828), fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = donor.name.ifBlank { "নামহীন রক্তদাতা" }, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1E293B))
                        Text(text = "মোবাইল: ${donor.phone ?: "প্রদান করা হয়নি"}", fontSize = 12.sp, color = Color(0xFF64748B))
                        Text(text = "এলাকা: ${donor.locationName ?: "অজ্ঞাত"}", fontSize = 11.sp, color = Color(0xFF94A3B8))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (donor.isAvailableDonor) Color(0xFFE8F5E9) else Color(0xFFFFEBEE))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (donor.isAvailableDonor) "উপলভ্য" else "অনুপলব্ধ",
                            fontSize = 11.sp,
                            color = if (donor.isAvailableDonor) Color(0xFF2E7D32) else Color(0xFFC62828),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
