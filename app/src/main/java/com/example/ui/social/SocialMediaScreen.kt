package com.example.ui.social

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import kotlinx.coroutines.launch

// Palette taken from the approved social-media design (dark, cyan → blue accent).
private val Obsidian = Color(0xFF09090B)
private val Charcoal = Color(0xFF121216)
private val CardDark = Color(0xFF18181D)
private val Zinc800 = Color(0xFF27272A)
private val Zinc400 = Color(0xFFA1A1AA)
private val Zinc200 = Color(0xFFE4E4E7)
private val AccentCyan = Color(0xFF00D2FF)
private val AccentBlue = Color(0xFF3A7BD5)
private val LikeRose = Color(0xFFF43F5E)
private val ElectricBrush = Brush.linearGradient(listOf(AccentCyan, AccentBlue))

private enum class PhotoFilter(val key: String, val label: String) {
    NONE("none", "স্বাভাবিক"),
    VIVID("vivid", "উজ্জ্বল"),
    WARM("warm", "ওয়ার্ম"),
    COOL("cool", "কুল"),
    MONO("mono", "সাদাকালো");

    fun colorFilter(): ColorFilter? = when (this) {
        NONE -> null
        VIVID -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.4f) })
        MONO -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
        WARM -> ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(1.2f)
                timesAssign(ColorMatrix().apply { setToScale(1.08f, 1f, 0.9f, 1f) })
            }
        )
        COOL -> ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(1.15f)
                timesAssign(ColorMatrix().apply { setToScale(0.92f, 1f, 1.08f, 1f) })
            }
        )
    }

    companion object {
        fun fromKey(key: String?): PhotoFilter = values().firstOrNull { it.key == key } ?: NONE
    }
}

private fun toBangla(value: Long): String {
    val digits = "০১২৩৪৫৬৭৮৯"
    return value.toString().map { if (it in '0'..'9') digits[it - '0'] else it }.joinToString("")
}

private fun timeAgo(post: SocialPost): String {
    val seconds = post.createdAt?.seconds ?: return "এইমাত্র"
    val diff = System.currentTimeMillis() / 1000 - seconds
    return when {
        diff < 60 -> "এইমাত্র"
        diff < 3600 -> "${toBangla(diff / 60)} মিনিট আগে"
        diff < 86400 -> "${toBangla(diff / 3600)} ঘণ্টা আগে"
        diff < 7 * 86400 -> "${toBangla(diff / 86400)} দিন আগে"
        diff < 30 * 86400 -> "${toBangla(diff / (7 * 86400))} সপ্তাহ আগে"
        else -> "${toBangla(diff / (30 * 86400))} মাস আগে"
    }
}

private fun postKey(post: SocialPost): String = post.postId.ifBlank { post.id }

@Composable
fun SocialMediaScreen(
    currentUserId: String,
    currentEmail: String?,
    userProfile: UserProfile?,
    repository: BloodAlertRepository,
    onReturnToBloodHome: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(0) } // 0 = For You, 1 = Profile
    var showComposer by remember { mutableStateOf(false) }
    var openedPostId by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<SocialPost?>(null) }
    val posts by repository.observeSocialPosts().collectAsState(initial = emptyList())

    val displayName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা"
    val openedPost = openedPostId?.let { id -> posts.firstOrNull { postKey(it) == id } }

    fun toggleLike(post: SocialPost) {
        val liked = currentUserId in post.likedBy
        scope.launch {
            repository.setSocialPostLiked(postKey(post), !liked).onFailure {
                Toast.makeText(context, "লাইক দেওয়া যায়নি। আবার চেষ্টা করুন।", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Obsidian)) {
        Column(Modifier.fillMaxSize()) {
            SocialTopBar(
                title = if (selectedTab == 0) "ফর ইউ" else displayName,
                onBack = onReturnToBloodHome,
                onUpload = { showComposer = true }
            )
            Box(Modifier.weight(1f)) {
                if (selectedTab == 0) {
                    SocialFeed(
                        posts = posts,
                        currentUserId = currentUserId,
                        displayName = displayName,
                        onOpen = { openedPostId = postKey(it) },
                        onLike = ::toggleLike,
                        onDelete = { pendingDelete = it },
                        onUpload = { showComposer = true }
                    )
                } else {
                    SocialProfile(
                        name = displayName,
                        email = currentEmail.orEmpty(),
                        bloodGroup = userProfile?.bloodGroup.orEmpty(),
                        posts = posts.filter { it.userId == currentUserId },
                        onOpen = { openedPostId = postKey(it) },
                        onUpload = { showComposer = true }
                    )
                }
            }
            SocialBottomBar(
                selectedTab = selectedTab,
                onHome = onReturnToBloodHome,
                onForYou = { selectedTab = 0 },
                onUpload = { showComposer = true },
                onProfile = { selectedTab = 1 }
            )
        }
    }

    if (showComposer) {
        PostComposerDialog(
            onDismiss = { showComposer = false },
            onPublish = { imageUri, caption, location, tagsText, filter, done ->
                scope.launch {
                    val upload = repository.uploadSocialImage(imageUri)
                    val url = upload.getOrNull()
                    if (url == null) {
                        Toast.makeText(context, "ছবি আপলোড হয়নি। ইন্টারনেট দেখে আবার চেষ্টা করুন।", Toast.LENGTH_LONG).show()
                        done(false)
                        return@launch
                    }
                    val tags = tagsText.split(" ", ",", "\n")
                        .map { it.trim().trimStart('#') }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(10)
                    val created = repository.createSocialPost(
                        SocialPost(
                            userId = currentUserId,
                            authorName = displayName,
                            authorEmail = currentEmail.orEmpty(),
                            caption = caption,
                            imageUrl = url,
                            location = location.ifBlank { null },
                            tags = tags,
                            filter = filter.key
                        )
                    )
                    if (created.isSuccess) {
                        Toast.makeText(context, "পোস্ট প্রকাশিত হয়েছে ✅", Toast.LENGTH_SHORT).show()
                        done(true)
                        showComposer = false
                        selectedTab = 0
                    } else {
                        Toast.makeText(context, "পোস্ট সংরক্ষণ করা যায়নি।", Toast.LENGTH_LONG).show()
                        done(false)
                    }
                }
            }
        )
    }

    openedPost?.let { post ->
        PostDetailDialog(
            post = post,
            isMine = post.userId == currentUserId,
            liked = currentUserId in post.likedBy,
            onLike = { toggleLike(post) },
            onDelete = { pendingDelete = post },
            onDismiss = { openedPostId = null }
        )
    }

    pendingDelete?.let { post ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = CardDark,
            title = { Text("পোস্ট মুছবেন?", color = Color.White) },
            text = { Text("ছবিটি সবার ফিড থেকে স্থায়ীভাবে মুছে যাবে।", color = Zinc400) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    openedPostId = null
                    scope.launch {
                        repository.deleteSocialPost(post).onFailure {
                            Toast.makeText(context, "পোস্ট মোছা যায়নি।", Toast.LENGTH_SHORT).show()
                        }
                    }
                }) { Text("মুছুন", color = LikeRose) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("বাতিল", color = Zinc400) } }
        )
    }
}

@Composable
private fun SocialTopBar(title: String, onBack: () -> Unit, onUpload: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Charcoal)
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = "ব্লাড অ্যালার্টে ফিরুন", tint = Color.White)
        }
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(ElectricBrush),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Public, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
        Spacer(Modifier.size(8.dp))
        Text(
            title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onUpload) {
            Icon(Icons.Default.AddAPhoto, contentDescription = "ছবি আপলোড", tint = AccentCyan)
        }
    }
}

@Composable
private fun SocialBottomBar(
    selectedTab: Int,
    onHome: () -> Unit,
    onForYou: () -> Unit,
    onUpload: () -> Unit,
    onProfile: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Charcoal)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomItem(Icons.Default.Home, "হোম", false, onHome)
        BottomItem(Icons.Default.Explore, "ফর ইউ", selectedTab == 0, onForYou)
        Column(
            modifier = Modifier.clickable(onClick = onUpload).padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(ElectricBrush),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Default.Add, contentDescription = "ছবি আপলোড করুন", tint = Color.White, modifier = Modifier.size(28.dp)) }
            Text("আপলোড", color = AccentCyan, fontSize = 10.sp)
        }
        BottomItem(Icons.Default.Person, "প্রোফাইল", selectedTab == 1, onProfile)
    }
}

@Composable
private fun BottomItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) AccentCyan else Zinc400, modifier = Modifier.size(24.dp))
        Text(label, color = if (selected) AccentCyan else Zinc400, fontSize = 11.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun Avatar(name: String, size: Int) {
    Box(
        Modifier.size(size.dp).clip(RoundedCornerShape((size / 3).dp)).background(ElectricBrush),
        contentAlignment = Alignment.Center
    ) {
        Text(name.trim().take(1).ifBlank { "র" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2.4f).sp)
    }
}

@Composable
private fun SocialFeed(
    posts: List<SocialPost>,
    currentUserId: String,
    displayName: String,
    onOpen: (SocialPost) -> Unit,
    onLike: (SocialPost) -> Unit,
    onDelete: (SocialPost) -> Unit,
    onUpload: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 24.dp)
    ) {
        // Quick "add a photo" bar (like the Facebook composer row)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardDark)
                    .border(BorderStroke(1.dp, Zinc800), RoundedCornerShape(20.dp))
                    .clickable(onClick = onUpload)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Avatar(displayName, 40)
                Spacer(Modifier.size(10.dp))
                Text("আপনার ছবি শেয়ার করুন...", color = Zinc400, modifier = Modifier.weight(1f))
                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AccentCyan)
            }
        }
        if (posts.isEmpty()) {
            item { EmptyState("এখনও কোনো ছবি নেই", "প্রথম ছবিটি আপনিই আপলোড করুন", onUpload) }
        }
        items(posts, key = { postKey(it) }) { post ->
            PostCard(
                post = post,
                isMine = post.userId == currentUserId,
                liked = currentUserId in post.likedBy,
                onOpen = { onOpen(post) },
                onLike = { onLike(post) },
                onDelete = { onDelete(post) }
            )
        }
    }
}

@Composable
private fun PostCard(
    post: SocialPost,
    isMine: Boolean,
    liked: Boolean,
    onOpen: () -> Unit,
    onLike: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(CardDark)
            .border(BorderStroke(1.dp, Zinc800), RoundedCornerShape(24.dp))
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(post.authorName, 40)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(post.authorName, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOfNotNull(post.location?.takeIf { it.isNotBlank() }, timeAgo(post)).joinToString(" • ")
                Text(sub, color = Zinc400, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (isMine) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "পোস্ট মুছুন", tint = Zinc400)
                }
            }
        }
        post.imageUrl?.let { url ->
            AsyncImage(
                model = url,
                contentDescription = "পোস্টের ছবি",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(4f / 3f)
                    .background(Color.Black)
                    .clickable(onClick = onOpen),
                contentScale = ContentScale.Crop,
                colorFilter = PhotoFilter.fromKey(post.filter).colorFilter()
            )
        }
        Column(Modifier.padding(12.dp)) {
            LikeButton(liked, post.likedBy.size.toLong(), onLike)
            if (post.caption.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(post.caption, color = Zinc200, lineHeight = 20.sp)
            }
            if (post.tags.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(post.tags.joinToString(" ") { "#$it" }, color = AccentCyan, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun LikeButton(liked: Boolean, count: Long, onClick: () -> Unit) {
    Row(
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 4.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
            contentDescription = if (liked) "লাইক সরান" else "লাইক দিন",
            tint = if (liked) LikeRose else Zinc200,
            modifier = Modifier.size(24.dp)
        )
        Spacer(Modifier.size(6.dp))
        Text(toBangla(count), color = if (liked) LikeRose else Zinc200, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun SocialProfile(
    name: String,
    email: String,
    bloodGroup: String,
    posts: List<SocialPost>,
    onOpen: (SocialPost) -> Unit,
    onUpload: () -> Unit
) {
    val totalLikes = posts.sumOf { it.likedBy.size }.toLong()
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            Column {
                // Cover
                Box(Modifier.fillMaxWidth().height(120.dp).background(Brush.linearGradient(listOf(Color(0xFF0B3A52), AccentBlue, AccentCyan))))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Row(Modifier.offset48(), verticalAlignment = Alignment.Bottom) {
                        Box(
                            Modifier.size(92.dp).clip(RoundedCornerShape(28.dp)).background(Obsidian).padding(4.dp)
                        ) { Avatar(name, 84) }
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElectricBrush)
                                .clickable(onClick = onUpload)
                                .padding(horizontal = 14.dp, vertical = 9.dp)
                        ) { Text("ছবি আপলোড করুন", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
                    }
                    Text(name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    if (email.isNotBlank()) Text(email, color = Zinc400, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CardDark).padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Stat(toBangla(posts.size.toLong()), "পোস্ট")
                        Stat(toBangla(totalLikes), "লাইক")
                        Stat(bloodGroup.ifBlank { "—" }, "রক্তের গ্রুপ")
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("আমার ছবি", color = AccentCyan, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(vertical = 8.dp))
                }
                if (posts.isEmpty()) EmptyState("আপনি এখনও কোনো ছবি দেননি", "প্লাস (+) চেপে প্রথম ছবি আপলোড করুন", onUpload)
            }
        }
        gridItems(posts, key = { postKey(it) }) { post ->
            AsyncImage(
                model = post.imageUrl,
                contentDescription = "আমার পোস্ট",
                modifier = Modifier.aspectRatio(1f).background(CardDark).clickable { onOpen(post) },
                contentScale = ContentScale.Crop,
                colorFilter = PhotoFilter.fromKey(post.filter).colorFilter()
            )
        }
    }
}

// Pulls the avatar row up over the cover image.
private fun Modifier.offset48(): Modifier = this.then(Modifier.offset(y = (-46).dp))

@Composable
private fun Stat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = Zinc400, fontSize = 11.sp)
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String, onUpload: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(subtitle, color = Zinc400, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.clip(RoundedCornerShape(14.dp)).background(ElectricBrush).clickable(onClick = onUpload).padding(horizontal = 18.dp, vertical = 10.dp)
        ) { Text("ছবি আপলোড করুন", color = Color.White, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun PostDetailDialog(
    post: SocialPost,
    isMine: Boolean,
    liked: Boolean,
    onLike: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardDark)
                .verticalScroll(rememberScrollState())
        ) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.authorName, 36)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    post.location?.takeIf { it.isNotBlank() }?.let {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(12.dp))
                            Text(it, color = Zinc400, fontSize = 11.sp)
                        }
                    }
                }
                if (isMine) {
                    IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "মুছুন", tint = LikeRose) }
                }
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "বন্ধ", tint = Zinc400) }
            }
            AsyncImage(
                model = post.imageUrl,
                contentDescription = "পোস্টের ছবি",
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).background(Color.Black),
                contentScale = ContentScale.Fit,
                colorFilter = PhotoFilter.fromKey(post.filter).colorFilter()
            )
            Column(Modifier.padding(14.dp)) {
                LikeButton(liked, post.likedBy.size.toLong(), onLike)
                if (post.caption.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(post.caption, color = Zinc200, lineHeight = 20.sp)
                }
                if (post.tags.isNotEmpty()) {
                    Text(post.tags.joinToString(" ") { "#$it" }, color = AccentCyan, fontSize = 13.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(timeAgo(post), color = Zinc400, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun PostComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (Uri, String, String, String, PhotoFilter, (Boolean) -> Unit) -> Unit
) {
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PhotoFilter.NONE) }
    var isUploading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) imageUri = uri }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardDark)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("নতুন ছবি আপলোড করুন", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, enabled = !isUploading) { Icon(Icons.Default.Close, contentDescription = "বন্ধ", tint = Zinc400) }
            }

            if (imageUri == null) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .border(BorderStroke(2.dp, Zinc800), RoundedCornerShape(20.dp))
                        .background(Obsidian)
                        .clickable { picker.launch("image/*") }
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = AccentCyan, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("গ্যালারি থেকে ছবি নির্বাচন করুন", color = Zinc200, fontWeight = FontWeight.SemiBold)
                    Text("শুধু ছবি, সর্বোচ্চ ১০ MB", color = Zinc400, fontSize = 12.sp)
                }
            } else {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
                    AsyncImage(
                        model = imageUri,
                        contentDescription = "প্রিভিউ",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        colorFilter = filter.colorFilter()
                    )
                    if (!isUploading) {
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.7f))
                                .clickable { picker.launch("image/*") }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text("পরিবর্তন করুন", color = Color.White, fontSize = 12.sp) }
                    }
                }
                Text("ফিল্টার", color = Zinc400, fontSize = 12.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhotoFilter.values().forEach { option ->
                        val selected = option == filter
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) AccentCyan.copy(alpha = 0.2f) else Obsidian)
                                .border(BorderStroke(1.dp, if (selected) AccentCyan else Zinc800), RoundedCornerShape(12.dp))
                                .clickable(enabled = !isUploading) { filter = option }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(option.label, color = if (selected) AccentCyan else Zinc400, fontSize = 11.sp, maxLines = 1) }
                    }
                }
            }

            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = Zinc800,
                focusedLabelColor = AccentCyan,
                unfocusedLabelColor = Zinc400,
                cursorColor = AccentCyan
            )
            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(500) },
                label = { Text("ক্যাপশন (ঐচ্ছিক)") },
                minLines = 2,
                enabled = !isUploading,
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it.take(100) },
                    label = { Text("লোকেশন") },
                    singleLine = true,
                    enabled = !isUploading,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it.take(100) },
                    label = { Text("#হ্যাশট্যাগ") },
                    singleLine = true,
                    enabled = !isUploading,
                    colors = fieldColors,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isUploading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = AccentCyan, strokeWidth = 2.dp)
                    Spacer(Modifier.size(8.dp))
                    Text("আপলোড হচ্ছে...", color = Zinc200)
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (imageUri != null && !isUploading) ElectricBrush else Brush.linearGradient(listOf(Zinc800, Zinc800)))
                    .clickable(enabled = imageUri != null && !isUploading) {
                        imageUri?.let { uri ->
                            isUploading = true
                            onPublish(uri, caption.trim(), location.trim(), tags, filter) { ok -> if (!ok) isUploading = false }
                        }
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) { Text("পোস্ট প্রকাশ করুন", color = Color.White, fontWeight = FontWeight.SemiBold) }
        }
    }
}
