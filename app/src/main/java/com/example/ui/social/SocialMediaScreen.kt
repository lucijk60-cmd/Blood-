package com.example.ui.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                        Text("সোশ্যাল মিডিয়া", fontWeight = FontWeight.Bold)
                        Text("Blood Alert কমিউনিটি", fontSize = 11.sp, color = Color.Gray)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onReturnToBloodHome) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "মূল অ্যাপে ফিরুন")
                    }
                },
                actions = {
                    IconButton(onClick = { showComposer = true }) {
                        Icon(Icons.Default.Add, contentDescription = "নতুন পোস্ট")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(modifier = Modifier.navigationBarsPadding()) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    icon = { Icon(Icons.Default.Public, contentDescription = null) },
                    label = { Text("ফর ইউ") }
                )
                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    icon = { Icon(Icons.Default.Person, contentDescription = null) },
                    label = { Text("প্রোফাইল") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onReturnToBloodHome,
                    icon = { Icon(Icons.Default.Home, contentDescription = null) },
                    label = { Text("হোম") }
                )
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showComposer = true }) {
                Icon(Icons.Default.Send, contentDescription = "পোস্ট করুন")
            }
        }
    ) { padding ->
        if (selectedTab == 0) {
            SocialFeed(
                posts = posts,
                currentUserId = currentUserId,
                modifier = Modifier.padding(padding)
            )
        } else {
            SocialProfile(
                profile = userProfile,
                email = currentEmail,
                posts = posts.filter { it.userId == currentUserId },
                modifier = Modifier.padding(padding)
            )
        }
    }

    if (showComposer) {
        PostComposerDialog(
            onDismiss = { showComposer = false },
            onPublish = { caption, location, tags ->
                scope.launch {
                    repository.createSocialPost(
                        SocialPost(
                            userId = currentUserId,
                            authorName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা",
                            authorEmail = currentEmail.orEmpty(),
                            caption = caption,
                            location = location.ifBlank { null },
                            tags = tags
                        )
                    )
                    showComposer = false
                }
            }
        )
    }
}

@Composable
private fun SocialFeed(posts: List<SocialPost>, currentUserId: String, modifier: Modifier = Modifier) {
    if (posts.isEmpty()) {
        EmptySocialState(modifier = modifier.fillMaxSize())
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 96.dp)
    ) {
        item {
            Text("কমিউনিটির পোস্ট", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        items(posts, key = { it.postId.ifBlank { it.id } }) { post ->
            SocialPostCard(post = post, isMine = post.userId == currentUserId)
        }
    }
}

@Composable
private fun SocialPostCard(post: SocialPost, isMine: Boolean) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).background(Color(0xFFC62828), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(post.authorName.take(1), color = Color.White, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.size(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(post.authorName, fontWeight = FontWeight.Bold)
                    Text(post.authorEmail, fontSize = 11.sp, color = Color.Gray, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (isMine) Text("আপনার পোস্ট", fontSize = 11.sp, color = Color(0xFFC62828))
            }
            Spacer(Modifier.height(10.dp))
            Text(post.caption, style = MaterialTheme.typography.bodyLarge)
            if (!post.location.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text("📍 ${post.location}", fontSize = 12.sp, color = Color.Gray)
            }
            if (post.tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(post.tags.joinToString(" ") { "#$it" }, color = Color(0xFFC62828), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SocialProfile(profile: UserProfile?, email: String?, posts: List<SocialPost>, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize().padding(18.dp)) {
        Text("আমার প্রোফাইল", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text(profile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(email.orEmpty(), color = Color.Gray)
        Spacer(Modifier.height(16.dp))
        Card {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceAround) {
                Text("${posts.size}\nপোস্ট", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text("${profile?.bloodGroup ?: "O+"}\nরক্তের গ্রুপ", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text("${profile?.locationName ?: "লোকেশন নেই"}\nঅবস্থান", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

@Composable
private fun EmptySocialState(modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Public, contentDescription = null, modifier = Modifier.size(52.dp), tint = Color(0xFFC62828))
        Spacer(Modifier.height(12.dp))
        Text("এখনও কোনো পোস্ট নেই", fontWeight = FontWeight.Bold)
        Text("প্রথম পোস্টটি আপনি করুন", color = Color.Gray)
    }
}

@Composable
private fun PostComposerDialog(onDismiss: () -> Unit, onPublish: (String, String, List<String>) -> Unit) {
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("নতুন পোস্ট") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(caption, { caption = it }, label = { Text("আপনার কথা") }, minLines = 3)
                OutlinedTextField(location, { location = it }, label = { Text("লোকেশন (ঐচ্ছিক)") })
                OutlinedTextField(tagsText, { tagsText = it }, label = { Text("হ্যাশট্যাগ, কমা দিয়ে") })
            }
        },
        confirmButton = {
            Button(onClick = { onPublish(caption.trim(), location.trim(), tagsText.split(",").map(String::trim).filter(String::isNotBlank)) }, enabled = caption.isNotBlank()) {
                Text("পাবলিশ")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
