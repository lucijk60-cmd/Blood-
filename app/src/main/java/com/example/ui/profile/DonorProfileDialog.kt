package com.example.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.window.Dialog
import com.example.data.model.UserProfile

@Composable
fun DonorProfileDialog(
    currentProfile: UserProfile?,
    onSaveProfile: (UserProfile) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(currentProfile?.name ?: "") }
    var bloodGroup by remember { mutableStateOf(currentProfile?.bloodGroup.orEmpty()) }
    var phone by remember { mutableStateOf(currentProfile?.phone ?: "") }
    var isAvailable by remember { mutableStateOf(currentProfile?.isAvailableDonor ?: false) }
    var notificationsEnabled by remember { mutableStateOf(currentProfile?.notificationsEnabled ?: true) }
    var locationName by remember { mutableStateOf(currentProfile?.locationName ?: "") }

    val bloodGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color(0xFFC62828)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "রক্তদাতা প্রোফাইল",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1E1E)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "বন্ধ করুন")
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Name
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("আপনার নাম") },
                    modifier = Modifier.fillMaxWidth().testTag("profile_name_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Blood Group Selection
                Text(
                    text = "আপনার রক্তের গ্রুপ নির্বাচন করুন:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFF555555)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bloodGroups.take(4).forEach { bg ->
                        BloodGroupChip(
                            group = bg,
                            isSelected = bloodGroup == bg,
                            onClick = { bloodGroup = bg }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    bloodGroups.drop(4).forEach { bg ->
                        BloodGroupChip(
                            group = bg,
                            isSelected = bloodGroup == bg,
                            onClick = { bloodGroup = bg }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Phone
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("যোগাযোগের নম্বর (ঐচ্ছিক)") },
                    placeholder = { Text("01XXXXXXXXX") },
                    modifier = Modifier.fillMaxWidth().testTag("profile_phone_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Area name
                OutlinedTextField(
                    value = locationName,
                    onValueChange = { locationName = it },
                    label = { Text("এলাকা / জেলা (যেমন: ধানমন্ডি, ঢাকা)") },
                    modifier = Modifier.fillMaxWidth().testTag("profile_location_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Donor Availability Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAFAFA), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "আমি রক্ত দিতে ইচ্ছুক",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "বন্ধ রাখলে জরুরি অ্যালার্ট পাঠানো হবে না",
                            fontSize = 11.sp,
                            color = Color(0xFF777777)
                        )
                    }
                    Switch(
                        checked = isAvailable,
                        onCheckedChange = { isAvailable = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFC62828))
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Notification Preference Switch
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFAFAFA), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "জরুরি পুশ নোটিফিকেশন",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = "৩০ কিমি এর মধ্যে রক্তের আবেদন নোটিফিকেশন",
                            fontSize = 11.sp,
                            color = Color(0xFF777777)
                        )
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = { notificationsEnabled = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFFC62828))
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Test Notification Button
                OutlinedButton(
                    onClick = {
                        com.example.util.EmergencyNotificationHelper.sendTestNotification(context)
                        android.widget.Toast.makeText(context, "টেস্ট নোটিফিকেশন পাঠানো হয়েছে! উপরে স্ট্যাটাস বার চেক করুন।", android.widget.Toast.LENGTH_LONG).show()
                    },
                    modifier = Modifier.fillMaxWidth().testTag("test_notification_button"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFC62828))
                ) {
                    Text("🔔 নোটিফিকেশন ও সাউন্ড টেস্ট করুন", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Save button
                Button(
                    onClick = {
                        if (bloodGroup.isBlank()) {
                            android.widget.Toast.makeText(context, "দয়া করে আপনার রক্তের গ্রুপ নির্বাচন করুন।", android.widget.Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val updated = (currentProfile ?: UserProfile()).copy(
                            name = name.ifBlank { "রক্তদাতা" },
                            bloodGroup = bloodGroup,
                            phone = phone.ifBlank { null },
                            isAvailableDonor = isAvailable,
                            notificationsEnabled = notificationsEnabled,
                            locationName = locationName.ifBlank { null }
                        )
                        onSaveProfile(updated)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("save_profile_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828))
                ) {
                    Text("প্রোফাইল সংরক্ষণ করুন", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Sign out button
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOut()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("sign_out_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                ) {
                    Icon(imageVector = Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সাইন আউট", fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun BloodGroupChip(
    group: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 64.dp, height = 38.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isSelected) Color(0xFFC62828) else Color(0xFFF0F0F0))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = group,
            color = if (isSelected) Color.White else Color(0xFF333333),
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            fontSize = 14.sp
        )
    }
}
