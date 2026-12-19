package com.example.ui.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdminUser
import com.example.data.repository.BloodAlertRepository
import com.example.ui.theme.LocalAppSemanticColors
import com.example.util.EmergencyNotificationHelper
import com.example.util.EmergencyNotificationResult
import com.example.util.GeoUtils
import com.google.firebase.auth.FirebaseAuth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminControlScreen(
    repository: BloodAlertRepository,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val semantic = LocalAppSemanticColors.current
    val currentEmail = FirebaseAuth.getInstance().currentUser?.email ?: ""
    val isSuperAdmin = AdminUser.isSuperAdmin(currentEmail)

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val tabs = if (isSuperAdmin) {
        listOf("ব্যানার", "অ্যাডমিন", "আবেদন", "রক্তদাতা")
    } else {
        listOf("ব্যানার", "আবেদন ও পরিসংখ্যান", "রক্তদাতা")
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
                            text = if (isSuperAdmin) "সুপার অ্যাডমিন প্যানেল" else "অ্যাডমিন প্যানেল",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = currentEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSuperAdmin) semantic.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "ফিরে যান"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            val result = EmergencyNotificationHelper.sendTestNotification(context)
                            val message = if (result == EmergencyNotificationResult.POSTED) {
                                "এই ডিভাইসে নোটিফিকেশন পরীক্ষা সফল হয়েছে; এটি কোনো ডোনারকে পাঠানো হয়নি।"
                            } else {
                                "এই ডিভাইসে নোটিফিকেশন পরীক্ষা ব্যর্থ: $result"
                            }
                            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = "টেস্ট নোটিফিকেশন পাঠান",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(12.dp),
                color = if (isSuperAdmin) semantic.successContainer else semantic.warningContainer,
                border = BorderStroke(
                    1.dp,
                    if (isSuperAdmin) semantic.successBorder else semantic.warningBorder
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isSuperAdmin) Icons.Rounded.Security else Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (isSuperAdmin) semantic.onSuccessContainer else semantic.onWarningContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isSuperAdmin) {
                            "সুপার অ্যাডমিন সক্রিয়: ব্যানার পরিবর্তন, অ্যাডমিন ব্যবস্থাপনা এবং সকল জরুরি আবেদন নিয়ন্ত্রণ করতে পারবেন।"
                        } else {
                            "অ্যাডমিন মোড: ব্যানার আপডেট, সক্রিয় আবেদন পরিচালনা ও রক্তদাতা ডিরেক্টরি দেখতে পারবেন।"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            PrimaryTabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTabIndex == index,
                        onClick = { selectedTabIndex = index },
                        text = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            if (isSuperAdmin) {
                when (selectedTabIndex) {
                    0 -> BannerManagementTab(repository = repository, currentEmail = currentEmail)
                    1 -> AdminManagementTab(
                        repository = repository,
                        admins = adminsList,
                        currentEmail = currentEmail,
                        isSuperAdmin = true
                    )
                    2 -> ManageRequestsTab(repository = repository, requests = activeRequests)
                    3 -> DonorsDirectoryTab(donors = allDonors)
                }
            } else {
                when (selectedTabIndex) {
                    0 -> BannerManagementTab(repository = repository, currentEmail = currentEmail)
                    1 -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, semantic.cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "সংক্ষিপ্ত পরিসংখ্যান",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "সক্রিয় আবেদন: ${GeoUtils.toBengaliNumber(activeRequests.size)} টি • নিবন্ধিত রক্তদাতা: ${GeoUtils.toBengaliNumber(allDonors.size)} জন",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp)
                                    )
                                }
                            }
                            ManageRequestsTab(repository = repository, requests = activeRequests)
                        }
                    }
                    2 -> DonorsDirectoryTab(donors = allDonors)
                }
            }
        }
    }
}
