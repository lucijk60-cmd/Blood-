package com.example.ui.social

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Social Media", fontWeight = FontWeight.Bold)
                        Text("সামাজিক ছবি শেয়ারিং কমিউনিটি", fontSize = 11.sp, color = Color.Gray)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onReturnToBloodHome) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back to Blood Alert")
                    }
                },
                actions = {
                    IconButton(onClick = { showComposer = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Create image post")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Public, contentDescription = "For You") },
                    label = { Text("For You") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                    label = { Text("Profile") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onReturnToBloodHome,
                    icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                    label = { Text("Home") }
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showComposer = true }) {
                Icon(Icons.Default.Add, contentDescription = "Upload image")
            }
        }
    ) { padding ->
        if (selectedTab == 0) {
            SocialFeed(posts, currentUserId, Modifier.padding(padding))
        } else {
            SocialProfile(userProfile, currentEmail, posts.filter { it.userId == currentUserId }, Modifier.padding(padding))
        }
    }

    if (showComposer) {
        PostComposerDialog(
            onDismiss = { showComposer = false },
            onPublish = { imageUri, caption ->
                scope.launch {
                    val uploadResult = repository.uploadSocialImage(imageUri)
                    uploadResult.onSuccess { imageUrl ->
                        repository.createSocialPost(
                            SocialPost(
                                userId = currentUserId,
                                authorName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা / Blood Donor",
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
private fun SocialFeed(posts: List<SocialPost>, currentUserId: String, modifier: Modifier = Modifier) {
    if (posts.isEmpty()) {
        EmptySocialState(modifier.fillMaxSize())
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
    ) {
        item {
            Text("For You / সবার পোস্ট", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(posts, key = { it.postId.ifBlank { it.id } }) { post ->
            SocialPostCard(post, post.userId == currentUserId)
        }
    }
}

@Composable
private fun SocialPostCard(post: SocialPost, isMine: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(42.dp).background(Color(0xFFC62828), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(post.authorName.take(1), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName, fontWeight = FontWeight.Bold)
                    Text(post.authorEmail, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (isMine) Text("You / আপনি", fontSize = 11.sp, color = Color(0xFFC62828))
            }
            post.imageUrl?.let { imageUrl ->
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Social media image",
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    contentScale = ContentScale.Crop
                )
            }
            if (post.caption.isNotBlank()) {
                Text(post.caption, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun SocialProfile(profile: UserProfile?, email: String?, posts: List<SocialPost>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(18.dp)) {
        Text("Profile / প্রোফাইল", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text(profile?.name?.takeIf { it.isNotBlank() } ?: "Blood Donor / রক্তদাতা", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(email.orEmpty(), color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        Card {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceAround) {
                Text("${posts.size}\nPosts / পোস্ট", textAlign = TextAlign.Center)
                Text("${profile?.bloodGroup?.takeIf { it.isNotBlank() } ?: "—"}\nBlood Group / রক্তের গ্রুপ", textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun EmptySocialState(modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(52.dp), tint = Color(0xFFC62828))
        Spacer(Modifier.height(12.dp))
        Text("No image posts yet / এখনও কোনো ছবি নেই", fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text("Upload the first photo / প্রথম ছবিটি আপলোড করুন", color = Color.Gray, textAlign = TextAlign.Center)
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
        title = { Text("Upload Image / ছবি আপলোড") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { picker.launch("image/*") }, enabled = !isUploading, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(if (imageUri == null) "Choose from phone / ফোন থেকে বাছাই" else "Change image / ছবি বদলান")
                }
                imageUri?.let { uri ->
                    AsyncImage(model = uri, contentDescription = "Selected image", modifier = Modifier.fillMaxWidth().height(150.dp), contentScale = ContentScale.Crop)
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Caption (optional) / ক্যাপশন (ঐচ্ছিক)") },
                    minLines = 2,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Only image files are allowed. Maximum 10 MB. / শুধু ছবি, সর্বোচ্চ ১০ MB।", fontSize = 11.sp, color = Color.Gray)
                if (isUploading) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Spacer(Modifier.size(8.dp))
                        Text("Uploading... / আপলোড হচ্ছে...")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { imageUri?.let { isUploading = true; onPublish(it, caption.trim()) } },
                enabled = imageUri != null && !isUploading
            ) { Text("Post / পোস্ট") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !isUploading) { Text("Cancel / বাতিল") } }
    )
}
