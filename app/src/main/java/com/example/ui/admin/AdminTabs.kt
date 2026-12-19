package com.example.ui.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AdminUser
import com.example.data.model.BloodRequest
import com.example.data.model.HomeBannerConfig
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import com.example.ui.components.BloodGroupMedallion
import com.example.ui.components.SemanticStatusBadge
import com.example.ui.theme.LocalAppSemanticColors
import com.example.util.EmergencyNotificationHelper
import com.example.util.EmergencyNotificationResult
import com.example.util.GeoUtils
import com.example.util.SafeUrlValidator
import kotlinx.coroutines.launch

@Composable
fun BannerManagementTab(
    repository: BloodAlertRepository,
    currentEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current
    val bannerConfig by repository.observeHomeBanner().collectAsState(initial = null)

    var imageUrlInput by remember(bannerConfig) { mutableStateOf(bannerConfig?.imageUrl ?: "") }
    var titleInput by remember(bannerConfig) {
        mutableStateOf(bannerConfig?.title?.ifBlank { null } ?: "জরুরি রক্তদানে এগিয়ে আসুন")
    }
    var subtitleInput by remember(bannerConfig) {
        mutableStateOf(
            bannerConfig?.subtitle?.ifBlank { null }
                ?: "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন"
        )
    }
    var clickUrlInput by remember(bannerConfig) { mutableStateOf(bannerConfig?.clickActionUrl ?: "") }
    var isVisibleInput by remember(bannerConfig) { mutableStateOf(bannerConfig?.isVisible ?: true) }
    var isSaving by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Banner Control Header
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "মূল পাতার ব্যানার ও প্রচারণা নিয়ন্ত্রণ",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "ছবির লিংক (https://...) দিলে অথবা নিচের প্রিসেট ব্যবহার করলে হোম স্ক্রিনের ব্যানার তাৎক্ষণিকভাবে পরিবর্তিত হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Live Preview
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = "লাইভ প্রিভিউ",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp)),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                        ) {
                            if (imageUrlInput.isNotBlank() && SafeUrlValidator.isValidHttpUrl(imageUrlInput)) {
                                AsyncImage(
                                    model = imageUrlInput.trim(),
                                    contentDescription = "ব্যানার প্রিভিউ",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    placeholder = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                                    error = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628)
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                                    contentDescription = "ডিফল্ট ব্যানার প্রিভিউ",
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
                                                Color(0x40000000),
                                                Color(0xD8000000)
                                            ),
                                            startY = 50f
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = titleInput.ifBlank { "জরুরি রক্তদানে এগিয়ে আসুন" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitleInput.ifBlank { "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFF1F5F9),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "রেডিমেড ব্যানার প্রিসেট",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedButton(
                        onClick = {
                            imageUrlInput = ""
                            titleInput = "জরুরি রক্তদানে এগিয়ে আসুন"
                            subtitleInput = "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("ডিফল্ট রক্তদান আর্টওয়ার্ক ব্যানার")
                    }

                    OutlinedButton(
                        onClick = {
                            imageUrlInput = ""
                            titleInput = "রক্তদান জীবনদান | জরুরি রক্তের সেবা"
                            subtitleInput = "নিকটস্থ রক্তদাতাদের সাথে দ্রুত যোগাযোগ করুন"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("হাসপাতাল ও রক্তদান সচেতনতা ছবি")
                    }
                }
            }
        }

        // Custom Form
        item {
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "কাস্টম ব্যানার তথ্য",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    OutlinedTextField(
                        value = imageUrlInput,
                        onValueChange = { imageUrlInput = it },
                        label = { Text("ছবির লিংক (https://... অথবা খালি রাখুন)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("ব্যানার শিরোনাম") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = subtitleInput,
                        onValueChange = { subtitleInput = it },
                        label = { Text("বিস্তারিত বার্তা") },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )

                    OutlinedTextField(
                        value = clickUrlInput,
                        onValueChange = { clickUrlInput = it },
                        label = { Text("ক্লিক লিংক (ঐচ্ছিক https://...)") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "মূল পাতায় ব্যানার প্রদর্শন",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "বন্ধ রাখলে ব্যবহারকারীরা ব্যানার দেখতে পাবেন না",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isVisibleInput,
                            onCheckedChange = { isVisibleInput = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                        )
                    }

                    Button(
                        onClick = {
                            if (!SafeUrlValidator.isValidHttpsUrl(imageUrlInput, allowBlank = true)) {
                                Toast.makeText(context, "ছবির লিংকটি অবশ্যই https:// হতে হবে।", Toast.LENGTH_LONG).show()
                                return@Button
                            }
                            if (!SafeUrlValidator.isValidHttpsUrl(clickUrlInput, allowBlank = true)) {
                                Toast.makeText(context, "ক্লিক লিংকটি অবশ্যই https:// হতে হবে।", Toast.LENGTH_LONG).show()
                                return@Button
                            }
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
                                    Toast.makeText(context, "ব্যানার সফলভাবে আপডেট করা হয়েছে।", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, "আপডেট ব্যর্থ: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_banner_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("ব্যানার সংরক্ষণ করুন", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminManagementTab(
    repository: BloodAlertRepository,
    admins: List<AdminUser>,
    currentEmail: String,
    isSuperAdmin: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current

    var newAdminEmailInput by remember { mutableStateOf("") }
    var isAdding by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isSuperAdmin) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, semantic.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "নতুন অ্যাডমিন যোগ করুন",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = newAdminEmailInput,
                                onValueChange = { newAdminEmailInput = it },
                                placeholder = { Text("অ্যাডমিনের Gmail অ্যাড্রেস") },
                                modifier = Modifier.weight(1f),
                                singleLine = true
                            )
                            Button(
                                onClick = {
                                    val emailTrim = newAdminEmailInput.trim()
                                    if (!emailTrim.contains("@") || !emailTrim.contains(".")) {
                                        Toast.makeText(context, "সঠিক ইমেইল অ্যাড্রেস লিখুন।", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    isAdding = true
                                    scope.launch {
                                        val res = repository.addAdmin(emailTrim, currentEmail)
                                        isAdding = false
                                        res.onSuccess {
                                            Toast.makeText(context, "অ্যাডমিন সফলভাবে যোগ করা হয়েছে।", Toast.LENGTH_SHORT).show()
                                            newAdminEmailInput = ""
                                        }.onFailure { err ->
                                            Toast.makeText(context, "ব্যর্থ: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                        }
                                    }
                                },
                                enabled = !isAdding,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.heightIn(min = 52.dp)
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
                text = "নিবন্ধিত অ্যাডমিন (${GeoUtils.toBengaliNumber(admins.size)})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(admins, key = { it.email }) { admin ->
            val isThisSuperAdmin = AdminUser.isSuperAdmin(admin.email)

            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isThisSuperAdmin) semantic.successContainer else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.dp,
                    if (isThisSuperAdmin) semantic.successBorder else semantic.cardBorder
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = admin.email,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (isThisSuperAdmin) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (isThisSuperAdmin) {
                                "সুপার অ্যাডমিন (সংরক্ষিত ও অপরিবর্তনীয়)"
                            } else {
                                "অ্যাডমিন • যোগ করেছেন: ${admin.addedBy}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (isThisSuperAdmin) {
                        SemanticStatusBadge(
                            text = "সুরক্ষিত",
                            icon = Icons.Rounded.Lock,
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = semantic.onSuccessContainer,
                            borderColor = semantic.successBorder
                        )
                    } else if (isSuperAdmin) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    val res = repository.removeAdmin(admin.email, currentEmail)
                                    res.onSuccess {
                                        Toast.makeText(context, "${admin.email} অপসারিত হয়েছে।", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "অপসারণ ব্যর্থ: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Delete,
                                contentDescription = "অ্যাডমিন অপসারণ",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ManageRequestsTab(
    repository: BloodAlertRepository,
    requests: List<BloodRequest>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "সক্রিয় আবেদন (${GeoUtils.toBengaliNumber(requests.size)} টি)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (requests.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, semantic.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "বর্তমানে কোনো সক্রিয় আবেদন নেই।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            items(requests, key = { it.requestId }) { req ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, semantic.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${req.patientName} (${req.bloodGroup})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${GeoUtils.toBengaliNumber(req.bagsCount)} ব্যাগ",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "স্থান: ${req.locationName ?: "অজ্ঞাত"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "যোগাযোগ: ${req.whatsappNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    val result = EmergencyNotificationHelper.sendEmergencyAlertNotification(context, req, null)
                                    val message = if (result == EmergencyNotificationResult.POSTED) {
                                        "এই ডিভাইসে আবেদন অ্যালার্ট প্রদর্শিত হয়েছে।"
                                    } else {
                                        "অ্যালার্ট প্রদর্শিত হয়নি: $result"
                                    }
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("অ্যালার্ট", style = MaterialTheme.typography.labelMedium)
                            }

                            Button(
                                onClick = {
                                    scope.launch {
                                        repository.updateRequestStatus(req.requestId, "FULFILLED")
                                            .onSuccess {
                                                Toast.makeText(context, "আবেদনটি সম্পন্ন চিহ্নিত হয়েছে।", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, "আপডেট ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = semantic.whatsappGreen,
                                    contentColor = semantic.onWhatsappGreen
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("সম্পন্ন", style = MaterialTheme.typography.labelMedium)
                            }

                            IconButton(
                                onClick = {
                                    scope.launch {
                                        repository.deleteBloodRequest(req.requestId)
                                            .onSuccess {
                                                Toast.makeText(context, "আবেদনটি মুছে ফেলা হয়েছে।", Toast.LENGTH_SHORT).show()
                                            }
                                            .onFailure {
                                                Toast.makeText(context, "মুছতে ব্যর্থ: ${it.localizedMessage}", Toast.LENGTH_SHORT).show()
                                            }
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "আবেদন মুছুন",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun DonorsDirectoryTab(donors: List<UserProfile>) {
    val semantic = LocalAppSemanticColors.current
    var searchQuery by remember { mutableStateOf("") }

    val filteredDonors = remember(donors, searchQuery) {
        if (searchQuery.isBlank()) {
            donors
        } else {
            donors.filter { donor ->
                donor.name.contains(searchQuery, ignoreCase = true) ||
                    donor.bloodGroup.contains(searchQuery, ignoreCase = true) ||
                    (donor.locationName?.contains(searchQuery, ignoreCase = true) == true)
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("নাম, রক্তের গ্রুপ বা এলাকা দিয়ে খুঁজুন...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        item {
            Text(
                text = "মোট নিবন্ধিত রক্তদাতা: ${GeoUtils.toBengaliNumber(filteredDonors.size)} জন",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(filteredDonors, key = { it.userId }) { donor ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, semantic.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BloodGroupMedallion(
                        bloodGroup = donor.bloodGroup,
                        size = 44.dp,
                        filled = false
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = donor.name.ifBlank { "রক্তদাতা" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "ফোন: ${donor.phone ?: "যুক্ত নেই"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "এলাকা: ${donor.locationName ?: "অজ্ঞাত"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (donor.isAvailableDonor) semantic.successContainer else semantic.dangerContainer,
                        border = BorderStroke(
                            1.dp,
                            if (donor.isAvailableDonor) semantic.successBorder else semantic.dangerBorder
                        )
                    ) {
                        Text(
                            text = if (donor.isAvailableDonor) "উপলভ্য" else "অনুপলব্ধ",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (donor.isAvailableDonor) semantic.onSuccessContainer else semantic.onDangerContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}
