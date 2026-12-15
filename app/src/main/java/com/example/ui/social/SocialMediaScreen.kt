package com.example.ui.social

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CompassCalibration
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import kotlinx.coroutines.launch

private val Obsidian = Color(0xFF09090B)
private val Charcoal = Color(0xFF121216)
private val CardDark = Color(0xFF18181D)
private val BorderDark = Color(0xFF29292F)
private val TextMuted = Color(0xFFA1A1AA)
private val Cyan = Color(0xFF00D2FF)
private val Blue = Color(0xFF3A7BD5)
private val Electric = Brush.linearGradient(listOf(Cyan, Blue))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialMediaScreen(
    currentUserId: String,
    currentEmail: String?,
    userProfile: UserProfile?,
    repository: BloodAlertRepository,
    onReturnToBloodHome: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(0) }
    var showComposer by remember { mutableStateOf(false) }
    val posts by repository.observeSocialPosts().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = Obsidian,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(Electric),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Text(if (selectedTab == 0) "For You" else "Profile", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onReturnToBloodHome) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back to Blood Alert", tint = TextMuted)
                    }
                },
                actions = {
                    if (selectedTab == 0) {
                        IconButton(onClick = { showComposer = true }) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Upload photo", tint = Cyan)
                        }
                    }
                    IconButton(onClick = {}) {
                        Icon(Icons.Default.NotificationsNone, contentDescription = "Notifications", tint = TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Obsidian)
            )
        },
        bottomBar = {
            SocialBottomBar(selectedTab = selectedTab, onSelect = { selectedTab = it }, onUpload = { showComposer = true }, onHome = onReturnToBloodHome)
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().background(Obsidian).padding(padding)) {
            if (selectedTab == 0) {
                ForYouView(posts = posts, currentUserId = currentUserId, userProfile = userProfile, onUpload = { showComposer = true })
            } else {
                ProfileView(profile = userProfile, email = currentEmail, posts = posts.filter { it.userId == currentUserId }, onUpload = { showComposer = true })
            }
        }
    }

    if (showComposer) {
        PostComposerDialog(
            onDismiss = { showComposer = false },
            onPublish = { imageUri, caption ->
                scope.launch {
                    repository.uploadSocialImage(imageUri).onSuccess { imageUrl ->
                        repository.createSocialPost(
                            SocialPost(
                                userId = currentUserId,
                                authorName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Blood Donor",
                                authorEmail = currentEmail.orEmpty(),
                                caption = caption,
                                imageUrl = imageUrl
                            )
                        )
                        showComposer = false
                    }
                }
            }
        )
    }
}

@Composable
private fun ForYouView(posts: List<SocialPost>, currentUserId: String, userProfile: UserProfile?, onUpload: () -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, top = 8.dp, end = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { StoryStrip(posts = posts, userProfile = userProfile, onUpload = onUpload) }
        item {
            Text("For You", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 2.dp))
        }
        if (posts.isEmpty()) {
            item { EmptySocialState(onUpload) }
        } else {
            items(posts, key = { it.postId.ifBlank { it.id } }) { post ->
                SocialPostCard(post = post, isMine = post.userId == currentUserId)
            }
        }
    }
}

@Composable
private fun StoryStrip(posts: List<SocialPost>, userProfile: UserProfile?, onUpload: () -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(13.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
        item {
            StoryAvatar(name = "Add photo", imageUrl = null, isAdd = true, onClick = onUpload)
        }
        items(posts.take(8), key = { "story_${it.postId.ifBlank { it.id }}" }) { post ->
            StoryAvatar(name = post.authorName.ifBlank { "Donor" }, imageUrl = post.imageUrl, isAdd = false, onClick = {})
        }
        if (posts.isEmpty()) {
            item { StoryAvatar(name = userProfile?.name ?: "Community", imageUrl = null, isAdd = false, onClick = {}) }
        }
    }
}

@Composable
private fun StoryAvatar(name: String, imageUrl: String?, isAdd: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(70.dp).clickable(onClick = onClick)) {
        Box(
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(if (isAdd) Electric else Brush.linearGradient(listOf(Color(0xFF7C3AED), Cyan))).padding(2.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)).background(Obsidian), contentAlignment = Alignment.Center) {
                if (!imageUrl.isNullOrBlank()) {
                    AsyncImage(model = imageUrl, contentDescription = name, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)), contentScale = ContentScale.Crop)
                } else if (isAdd) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Cyan, modifier = Modifier.size(27.dp))
                } else {
                    Text(name.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(name, color = if (isAdd) TextMuted else Color(0xFFD4D4D8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SocialPostCard(post: SocialPost, isMine: Boolean) {
    Card(shape = RoundedCornerShape(22.dp), colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = CardDark), modifier = Modifier.fillMaxWidth()) {
        Column {
            Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(Electric), contentAlignment = Alignment.Center) {
                    Text(post.authorName.take(1).uppercase(), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName.ifBlank { "Blood Donor" }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(if (isMine) "You / আপনি" else "Blood Alert community", color = TextMuted, fontSize = 11.sp)
                }
                Icon(Icons.Default.Tune, contentDescription = "Post options", tint = TextMuted, modifier = Modifier.size(19.dp))
            }
            post.imageUrl?.let { imageUrl ->
                AsyncImage(model = imageUrl, contentDescription = "Photo post", modifier = Modifier.fillMaxWidth().height(320.dp), contentScale = ContentScale.Crop)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    Icon(Icons.Default.Public, contentDescription = "Like", tint = Cyan, modifier = Modifier.size(22.dp))
                    Icon(Icons.Default.Send, contentDescription = "Share", tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Icon(Icons.Default.BookmarkBorder, contentDescription = "Save", tint = TextMuted, modifier = Modifier.size(22.dp))
            }
            if (post.caption.isNotBlank()) {
                Text(post.caption, color = Color(0xFFE4E4E7), fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 15.dp))
            }
        }
    }
}

@Composable
private fun ProfileView(profile: UserProfile?, email: String?, posts: List<SocialPost>, onUpload: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 18.dp)) {
        item {
            Column {
                Box(Modifier.fillMaxWidth().height(145.dp).background(Brush.linearGradient(listOf(Color(0xFF102A43), Color(0xFF09090B))))) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Obsidian))))
                    IconButton(onClick = {}) { Icon(Icons.Default.Settings, contentDescription = "Settings", tint = TextMuted) }
                }
                Column(Modifier.padding(horizontal = 16.dp).offsetProfile()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                        Box(Modifier.size(92.dp).clip(RoundedCornerShape(27.dp)).background(Electric).padding(3.dp)) {
                            Box(Modifier.fillMaxSize().clip(RoundedCornerShape(23.dp)).background(CardDark), contentAlignment = Alignment.Center) {
                                Text((profile?.name?.take(1) ?: "B").uppercase(), color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.padding(bottom = 2.dp)) {
                            Button(onClick = onUpload, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Upload", fontSize = 11.sp)
                            }
                            IconButton(onClick = {}, modifier = Modifier.size(35.dp).border(1.dp, BorderDark, RoundedCornerShape(12.dp)).background(CardDark, RoundedCornerShape(12.dp))) { Icon(Icons.Default.Tune, contentDescription = "Edit profile", tint = TextMuted, modifier = Modifier.size(17.dp)) }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    Text(profile?.name?.takeIf { it.isNotBlank() } ?: "Blood Donor", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text(email.orEmpty(), color = TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("রক্তদাতা ও community member • Blood Alert", color = Color(0xFFD4D4D8), fontSize = 13.sp, modifier = Modifier.padding(top = 7.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Cyan, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(3.dp)); Text(profile?.locationName ?: "Bangladesh", color = TextMuted, fontSize = 11.sp)
                    }
                    ProfileStats(posts.size, profile?.bloodGroup ?: "O+")
                    ProfileTabs()
                }
            }
        }
        if (posts.isEmpty()) {
            item { EmptySocialState(onUpload) }
        } else {
            item {
                Row(Modifier.fillMaxWidth().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    posts.take(3).forEach { post ->
                        AsyncImage(model = post.imageUrl, contentDescription = "Post", modifier = Modifier.weight(1f).height(110.dp).clip(RoundedCornerShape(7.dp)), contentScale = ContentScale.Crop)
                    }
                }
            }
        }
    }
}

private fun Modifier.offsetProfile(): Modifier = this.padding(top = 0.dp)

@Composable
private fun ProfileStats(postCount: Int, bloodGroup: String) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp).clip(RoundedCornerShape(17.dp)).background(CardDark).border(1.dp, BorderDark, RoundedCornerShape(17.dp)).padding(vertical = 10.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        StatItem(postCount.toString(), "Posts / পোস্ট")
        Box(Modifier.width(1.dp).height(29.dp).background(BorderDark))
        StatItem(bloodGroup, "Blood group / রক্ত")
        Box(Modifier.width(1.dp).height(29.dp).background(BorderDark))
        StatItem("30 km", "Alert radius")
    }
}

@Composable
private fun StatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp); Text(label, color = TextMuted, fontSize = 10.sp) }
}

@Composable
private fun ProfileTabs() {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp).border(1.dp, BorderDark, RoundedCornerShape(topStart = 13.dp, topEnd = 13.dp)), horizontalArrangement = Arrangement.SpaceEvenly) {
        TabIcon(Icons.Default.GridView, "Posts")
        TabIcon(Icons.Default.Image, "Photos")
        TabIcon(Icons.Default.BookmarkBorder, "Saved")
    }
}

@Composable
private fun TabIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(vertical = 9.dp)) { Icon(icon, contentDescription = label, tint = Cyan, modifier = Modifier.size(18.dp)); Text(label, color = TextMuted, fontSize = 9.sp) }
}

@Composable
private fun SocialBottomBar(selectedTab: Int, onSelect: (Int) -> Unit, onUpload: () -> Unit, onHome: () -> Unit) {
    Surface(color = Charcoal, tonalElevation = 0.dp, modifier = Modifier.navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().height(72.dp).border(1.dp, Color(0x3327272F)).padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            BottomNavItem(Icons.Default.Home, "Home", false, onHome)
            BottomNavItem(Icons.Default.CompassCalibration, "For You", selectedTab == 0, { onSelect(0) })
            Box(Modifier.size(54.dp).clip(RoundedCornerShape(18.dp)).background(Electric).clickable(onClick = onUpload), contentAlignment = Alignment.Center) { Icon(Icons.Default.Add, contentDescription = "Upload", tint = Color.White, modifier = Modifier.size(29.dp)) }
            BottomNavItem(Icons.Default.Person, "Profile", selectedTab == 1, { onSelect(1) })
        }
    }
}

@Composable
private fun BottomNavItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(65.dp).clickable(onClick = onClick)) {
        Icon(icon, contentDescription = label, tint = if (selected) Cyan else TextMuted, modifier = Modifier.size(23.dp))
        Text(label, color = if (selected) Cyan else TextMuted, fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun EmptySocialState(onUpload: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 60.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Image, contentDescription = null, tint = Cyan, modifier = Modifier.size(50.dp))
        Spacer(Modifier.height(12.dp))
        Text("No photos yet", color = Color.White, fontWeight = FontWeight.Bold)
        Text("এখনও কোনো ছবি নেই—প্রথম ছবিটি আপলোড করুন", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
        TextButton(onClick = onUpload) { Text("Upload photo", color = Cyan) }
    }
}

@Composable
private fun PostComposerDialog(onDismiss: () -> Unit, onPublish: (Uri, String) -> Unit) {
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> imageUri = uri }

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        containerColor = CardDark,
        titleContentColor = Color.White,
        textContentColor = TextMuted,
        title = { Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Image, contentDescription = null, tint = Cyan); Spacer(Modifier.width(8.dp)); Text("নতুন ছবি আপলোড করুন") } },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Button(onClick = { picker.launch("image/*") }, enabled = !isUploading, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null); Spacer(Modifier.width(8.dp)); Text(if (imageUri == null) "গ্যালারি থেকে ছবি নির্বাচন করুন" else "ছবি পরিবর্তন করুন")
                }
                imageUri?.let { AsyncImage(model = it, contentDescription = "Selected image", modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop) }
                OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("ক্যাপশন (ঐচ্ছিক)") }, minLines = 2, enabled = !isUploading, modifier = Modifier.fillMaxWidth())
                Text("শুধু JPG, PNG বা WEBP ছবি • সর্বোচ্চ ১০ MB", fontSize = 11.sp, color = TextMuted)
                if (isUploading) Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(20.dp), color = Cyan); Spacer(Modifier.width(8.dp)); Text("আপলোড হচ্ছে...", color = TextMuted) }
            }
        },
        confirmButton = { Button(onClick = { imageUri?.let { isUploading = true; onPublish(it, caption.trim()) } }, enabled = imageUri != null && !isUploading) { Text("Post / পোস্ট") } },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isUploading) { Text("বাতিল") } }
    )
}
