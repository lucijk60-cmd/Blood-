package com.example.ui.social

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.data.repository.BloodAlertRepository
import com.example.data.repository.SocialCommentsState
import com.example.data.repository.SocialFeedState
import com.example.ui.components.BloodGroupMedallion
import com.example.ui.components.SemanticStatusBadge
import com.example.ui.theme.LocalAppSemanticColors
import com.example.util.GeoUtils
import com.example.util.SafeUrlValidator
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SocialMediaScreen(
    currentUserId: String,
    currentEmail: String?,
    userProfile: UserProfile?,
    repository: BloodAlertRepository,
    onReturnToBloodHome: () -> Unit,
    createPostRequested: Boolean = false,
    onCreatePostRequestConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current

    var selectedFilter by remember { mutableIntStateOf(0) } // 0 = সকল পোস্ট, 1 = আমার পোস্ট
    var showComposer by remember { mutableStateOf(false) }
    var postPendingDelete by remember { mutableStateOf<SocialPost?>(null) }
    var postPendingComment by remember { mutableStateOf<SocialPost?>(null) }
    var feedRetryToken by remember { mutableIntStateOf(0) }

    LaunchedEffect(createPostRequested) {
        if (createPostRequested) {
            showComposer = true
            onCreatePostRequestConsumed()
        }
    }

    val feedFlow = remember(repository, feedRetryToken) { repository.observeSocialPostsState() }
    val feedState by feedFlow
        .collectAsState(initial = SocialFeedState.Loading)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                            Text(
                                text = "রক্তসাথী",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "কমিউনিটি",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onReturnToBloodHome,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("social_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "মূল পাতায় ফিরে যান",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showComposer = true },
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(48.dp)
                                .testTag("social_new_post_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "নতুন পোস্ট তৈরি করুন",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
    ) { padding ->
        val allPosts = (feedState as? SocialFeedState.Ready)?.posts.orEmpty()
        val visiblePosts = remember(allPosts, selectedFilter, currentUserId) {
            if (selectedFilter == 1) allPosts.filter { it.userId == currentUserId } else allPosts
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Compact feed filter keeps the timeline as the visual focus.
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedFilter == 0,
                        onClick = { selectedFilter = 0 },
                        label = {
                            Text(
                                text = "সবার পোস্ট",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    FilterChip(
                        selected = selectedFilter == 1,
                        onClick = { selectedFilter = 1 },
                        label = {
                            Text(
                                text = "আমার পোস্ট",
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

            when (feedState) {
                is SocialFeedState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "কমিউনিটি পোস্ট লোড হচ্ছে...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                is SocialFeedState.Error -> {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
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
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "কমিউনিটি ফিড লোড করা যায়নি",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = semantic.onDangerContainer
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = socialFeedErrorMessage(
                                        rawMessage = (feedState as SocialFeedState.Error).message,
                                        errorCode = (feedState as SocialFeedState.Error).errorCode
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { feedRetryToken++ },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("social_retry_feed_button")
                                ) {
                                    Text("আবার চেষ্টা করুন")
                                }
                            }
                        }
                    }
                }

                is SocialFeedState.Ready -> {
                    if (visiblePosts.isEmpty()) {
                        item {
                            EmptyCommunityState(
                                isMineOnly = selectedFilter == 1,
                                onCreatePost = { showComposer = true }
                            )
                        }
                    } else {
                        items(visiblePosts, key = { it.postId.ifBlank { it.id } }) { post ->
                            SocialPostCard(
                                post = post,
                                isMine = post.userId == currentUserId,
                                currentUserId = currentUserId,
                                repository = repository,
                                onDeleteClick = { postPendingDelete = post },
                                onCommentsClick = { postPendingComment = post }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showComposer) {
        PostComposerDialog(
            onDismiss = { showComposer = false },
            onPublish = { imageUri, caption ->
                var imageUrl: String? = null
                if (imageUri != null) {
                    val uploadResult = repository.uploadSocialImage(imageUri)
                    if (uploadResult.isFailure) {
                        return@PostComposerDialog Result.failure(
                            uploadResult.exceptionOrNull()
                                ?: IllegalStateException("ছবি আপলোড করা যায়নি।")
                        )
                    }
                    imageUrl = uploadResult.getOrNull()
                }
                val createResult = repository.createSocialPost(
                    SocialPost(
                        userId = currentUserId,
                        authorName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা",
                        caption = caption,
                        imageUrl = imageUrl,
                        location = userProfile?.locationName?.takeIf { it.isNotBlank() }
                    )
                )
                createResult.map { Unit }
            }
        )
    }

    postPendingComment?.let { target ->
        SocialCommentsDialog(
            post = target,
            currentUserId = currentUserId,
            currentUserName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা",
            repository = repository,
            onDismiss = { postPendingComment = null }
        )
    }

    postPendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { postPendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("পোস্ট মুছে ফেলবেন?") },
            text = { Text("এই কমিউনিটি পোস্টটি স্থায়ীভাবে মুছে ফেলা হবে।") },
            confirmButton = {
                Button(
                    onClick = {
                        val id = target.postId.ifBlank { target.id }
                        postPendingDelete = null
                        scope.launch {
                            repository.deleteSocialPost(id)
                                .onSuccess {
                                    Toast.makeText(context, "পোস্টটি মুছে ফেলা হয়েছে।", Toast.LENGTH_SHORT).show()
                                }
                                .onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        "মুছে ফেলা যায়নি: ${err.localizedMessage ?: "পুনরায় চেষ্টা করুন"}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("মুছে ফেলুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { postPendingDelete = null }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

internal fun socialFeedErrorMessage(rawMessage: String, errorCode: String? = null): String {
    val codeName = errorCode?.let { name ->
        FirebaseFirestoreException.Code.entries.firstOrNull { code -> code.name == name }
    } ?: FirebaseFirestoreException.Code.entries.firstOrNull { code ->
        rawMessage.contains(code.name, ignoreCase = true)
    }
    return when (codeName) {
        null -> when (errorCode) {
            "TIMEOUT" -> "কমিউনিটি ফিডের উত্তর পেতে দেরি হচ্ছে। ইন্টারনেট পরীক্ষা করে আবার চেষ্টা করুন।"
            "DATA_FORMAT" -> "কিছু পুরনো পোস্ট পড়া যাচ্ছে না। আবার চেষ্টা করুন বা সহায়তার জন্য জানান।"
            else -> "কমিউনিটি ফিড লোড করা যায়নি। ইন্টারনেট ও Firebase কনফিগারেশন পরীক্ষা করে আবার চেষ্টা করুন।"
        }
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "ডাটাবেস অনুমতি দেয়নি। Firebase Console-এ এই অ্যাপের Firestore rules deploy হয়েছে কিনা এবং আপনি সাইন ইন আছেন কিনা যাচাই করুন।"
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "আপনার সাইন-ইন সেশন শেষ হয়েছে। আবার সাইন ইন করে চেষ্টা করুন।"
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "সার্ভারে সংযোগ করা যাচ্ছে না। ইন্টারনেট পরীক্ষা করে আবার চেষ্টা করুন।"
        else -> "কমিউনিটি ফিড লোড করা যায়নি। ইন্টারনেট ও Firebase কনফিগারেশন পরীক্ষা করে আবার চেষ্টা করুন।"
    }
}

internal fun socialPostTimeLabel(createdAtMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
    if (createdAtMillis == null) return "সময় উল্লেখ নেই"
    val elapsed = (nowMillis - createdAtMillis).coerceAtLeast(0L)
    return when {
        elapsed < 60_000L -> "এইমাত্র"
        elapsed < 3_600_000L -> "${GeoUtils.toBengaliNumber((elapsed / 60_000L).toInt())} মিনিট আগে"
        elapsed < 86_400_000L -> "${GeoUtils.toBengaliNumber((elapsed / 3_600_000L).toInt())} ঘণ্টা আগে"
        elapsed < 172_800_000L -> "গতকাল"
        else -> "${GeoUtils.toBengaliNumber((elapsed / 86_400_000L).toInt())} দিন আগে"
    }
}

@Composable
private fun CommunityProfileCard(
    userProfile: UserProfile?,
    email: String?,
    myPostCount: Int,
    onCreatePost: () -> Unit
) {
    val semantic = LocalAppSemanticColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                BloodGroupMedallion(
                    bloodGroup = userProfile?.bloodGroup ?: "O+",
                    size = 46.dp,
                    filled = true
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = userProfile?.name?.takeIf { it.isNotBlank() } ?: "রক্তদাতা",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = buildString {
                        append("${GeoUtils.toBengaliNumber(myPostCount)} টি পোস্ট")
                        userProfile?.locationName?.takeIf { it.isNotBlank() }?.let {
                            append(" • $it")
                        } ?: email?.takeIf { it.isNotBlank() }?.let {
                            append(" • $it")
                        }
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onCreatePost,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("লিখুন", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun SocialPostCard(
    post: SocialPost,
    isMine: Boolean,
    currentUserId: String,
    repository: BloodAlertRepository,
    onDeleteClick: () -> Unit,
    onCommentsClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current
    val postId = post.postId.ifBlank { post.id }
    val likedFlow = remember(repository, postId, currentUserId) {
        repository.observeSocialPostLiked(postId, currentUserId)
    }
    val isLiked by likedFlow.collectAsState(initial = false)
    val likeCountFlow = remember(repository, postId) {
        repository.observeSocialPostLikeCount(postId)
    }
    val likeCount by likeCountFlow.collectAsState(initial = null)
    val bookmarkPreferences = remember(context) {
        context.getSharedPreferences("community_post_bookmarks", Context.MODE_PRIVATE)
    }
    val bookmarkKey = "saved_posts_$currentUserId"
    var isBookmarked by remember(postId, currentUserId) {
        mutableStateOf(
            bookmarkPreferences.getStringSet(bookmarkKey, emptySet())
                ?.contains(postId) == true
        )
    }
    var postMenuExpanded by remember(postId) { mutableStateOf(false) }
    val imageUrl = post.imageUrl?.trim()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 14.dp, top = 12.dp, bottom = 12.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = post.authorName.trim().take(1).ifBlank { "র" }.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = post.authorName.ifBlank { "রক্তদাতা" },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isMine) {
                            Spacer(modifier = Modifier.width(6.dp))
                            SemanticStatusBadge(
                                text = "আপনি",
                                icon = Icons.Rounded.Public,
                                containerColor = semantic.infoContainer,
                                contentColor = semantic.onInfoContainer,
                                borderColor = semantic.infoBorder
                            )
                        }
                    }
                    Text(
                        text = socialPostTimeLabel(post.createdAt?.toDate()?.time),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    if (!post.location.isNullOrBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = post.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (isMine) {
                    Box {
                        IconButton(
                            onClick = { postMenuExpanded = true },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "পোস্টের বিকল্প",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DropdownMenu(
                            expanded = postMenuExpanded,
                            onDismissRequest = { postMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("পোস্ট মুছুন") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    postMenuExpanded = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            }

            if (!imageUrl.isNullOrBlank() && SafeUrlValidator.isValidHttpUrl(imageUrl, allowBlank = false)) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "রক্তদাতা কমিউনিটি ছবি",
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                        .aspectRatio(1f),
                    contentScale = ContentScale.Crop
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        scope.launch {
                            repository.setSocialPostLiked(
                                postId = postId,
                                liked = !isLiked
                            ).onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "পছন্দ সংরক্ষণ করা যায়নি।",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("social_like_$postId")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isLiked) "পছন্দ সরিয়ে দিন" else "পছন্দ",
                        tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onCommentsClick,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("social_comments_$postId")
                ) {
                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "মন্তব্য দেখুন")
                }
                IconButton(
                    onClick = {
                        val shareText = buildString {
                            post.caption.trim().takeIf { it.isNotBlank() }?.let(::append)
                            imageUrl?.takeIf { SafeUrlValidator.isValidHttpUrl(it, allowBlank = false) }
                                ?.let { url ->
                                    if (isNotEmpty()) append("\n\n")
                                    append(url)
                                }
                        }
                        runCatching {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "পোস্ট শেয়ার করুন"))
                        }.onFailure {
                            Toast.makeText(context, "শেয়ার মেনু খোলা যায়নি।", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "পোস্ট শেয়ার করুন",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                    onClick = {
                        val savedPostIds = bookmarkPreferences
                            .getStringSet(bookmarkKey, emptySet())
                            ?.toMutableSet()
                            ?: mutableSetOf()
                        isBookmarked = if (isBookmarked) {
                            savedPostIds.remove(postId)
                            false
                        } else {
                            savedPostIds.add(postId)
                            true
                        }
                        bookmarkPreferences.edit()
                            .putStringSet(bookmarkKey, savedPostIds.toSet())
                            .apply()
                        Toast.makeText(
                            context,
                            if (isBookmarked) "এই ডিভাইসে পোস্টটি সংরক্ষণ করা হয়েছে।" else "সংরক্ষণ থেকে সরানো হয়েছে।",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("social_bookmark_$postId")
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                        contentDescription = if (isBookmarked) "সংরক্ষিত পোস্ট সরান" else "পোস্ট সংরক্ষণ করুন",
                        tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                likeCount?.let { count ->
                    Text(
                        text = if (count == 1L) "১ জন পছন্দ করেছেন" else "${GeoUtils.toBengaliNumber(count)} জন পছন্দ করেছেন",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (post.caption.isNotBlank()) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = post.authorName.ifBlank { "রক্তদাতা" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        Text(
                            text = post.caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                TextButton(
                    onClick = onCommentsClick,
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .testTag("social_view_comments_$postId")
                ) {
                    Text(
                        text = "মন্তব্য দেখুন",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun SocialCommentsDialog(
    post: SocialPost,
    currentUserId: String,
    currentUserName: String,
    repository: BloodAlertRepository,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val postId = post.postId.ifBlank { post.id }
    var commentText by remember(postId) { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var retryToken by remember(postId) { mutableIntStateOf(0) }
    val commentsFlow = remember(repository, postId, retryToken) {
        repository.observeSocialComments(postId)
    }
    val commentsState by commentsFlow.collectAsState(initial = SocialCommentsState.Loading)

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        title = { Text("মন্তব্য") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = post.caption.ifBlank { "ছবির পোস্ট" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                when (val state = commentsState) {
                    SocialCommentsState.Loading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                    is SocialCommentsState.Error -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        TextButton(onClick = { retryToken++ }) { Text("আবার চেষ্টা করুন") }
                    }
                    is SocialCommentsState.Ready -> {
                        if (state.comments.isEmpty()) {
                            Text(
                                text = "এখনও কোনো মন্তব্য নেই। প্রথম মন্তব্যটি লিখুন।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.comments, key = { it.commentId.ifBlank { it.id } }) { comment ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = if (comment.userId == currentUserId) "${comment.authorName} • আপনি" else comment.authorName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = comment.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it.take(1000) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("আপনার মন্তব্য") },
                    maxLines = 3,
                    enabled = !submitting
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    submitting = true
                    scope.launch {
                        repository.createSocialComment(postId, currentUserName, commentText)
                            .onSuccess { commentText = "" }
                            .onFailure { error ->
                                Toast.makeText(
                                    context,
                                    error.localizedMessage ?: "মন্তব্য পাঠানো যায়নি।",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        submitting = false
                    }
                },
                enabled = commentText.isNotBlank() && !submitting,
                modifier = Modifier.testTag("social_send_comment_button")
            ) {
                if (submitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Icon(Icons.Rounded.Send, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("পাঠান")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) { Text("বন্ধ করুন") }
        }
    )
}

@Composable
private fun EmptyCommunityState(
    isMineOnly: Boolean,
    onCreatePost: () -> Unit
) {
    val semantic = LocalAppSemanticColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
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
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (isMineOnly) "আপনার কোনো পোস্ট নেই" else "এখনও কোনো কমিউনিটি পোস্ট নেই",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "রক্তদানের অভিজ্ঞতা, ক্যাম্পেইন বা সচেতনতামূলক বার্তা শেয়ার করুন।",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onCreatePost,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("প্রথম পোস্ট করুন")
            }
        }
    }
}

@Composable
private fun PostComposerDialog(
    onDismiss: () -> Unit,
    onPublish: suspend (Uri?, String) -> Result<Unit>
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalAppSemanticColors.current

    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var caption by remember { mutableStateOf("") }
    var isUploading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            imageUri = uri
            errorMessage = null
        }
    }

    Dialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, semantic.cardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "কমিউনিটি পোস্ট তৈরি করুন",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                OutlinedTextField(
                    value = caption,
                    onValueChange = {
                        caption = it
                        errorMessage = null
                    },
                    label = { Text("আপনার বার্তা বা ক্যাপশন") },
                    placeholder = { Text("যেমন: আজ ঢাকা মেডিকেলে এক ব্যাগ রক্তদান সম্পন্ন হলো।") },
                    minLines = 3,
                    maxLines = 6,
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isUploading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("social_pick_image_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (imageUri == null) "ছবি যোগ করুন (ঐচ্ছিক)" else "ছবি পরিবর্তন করুন")
                }

                imageUri?.let { selectedUri ->
                    Box(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = selectedUri,
                            contentDescription = "নির্বাচিত ছবি",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        TextButton(
                            onClick = { imageUri = null },
                            enabled = !isUploading,
                            modifier = Modifier.align(Alignment.TopEnd)
                        ) {
                            Text("সরান", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }

                Text(
                    text = "সমর্থিত ফরম্যাট: JPG, PNG বা WEBP • সর্বোচ্চ ১০ মেগাবাইট",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (errorMessage != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = semantic.dangerContainer,
                        border = BorderStroke(1.dp, semantic.dangerBorder)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.onDangerContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isUploading,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Text("বাতিল")
                    }

                    Button(
                        onClick = {
                            val cleanCaption = caption.trim()
                            if (cleanCaption.isEmpty() && imageUri == null) {
                                errorMessage = "অনুগ্রহ করে বার্তা লিখুন অথবা একটি ছবি নির্বাচন করুন।"
                                return@Button
                            }
                            isUploading = true
                            errorMessage = null
                            scope.launch {
                                val result = onPublish(imageUri, cleanCaption)
                                isUploading = false
                                result.onSuccess {
                                    Toast.makeText(context, "পোস্ট সফলভাবে প্রকাশিত হয়েছে।", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                }.onFailure { err ->
                                    errorMessage = err.localizedMessage ?: "পোস্ট প্রকাশ করা যায়নি।"
                                }
                            }
                        },
                        enabled = !isUploading && (caption.isNotBlank() || imageUri != null),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("social_publish_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text("প্রকাশ করুন", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
