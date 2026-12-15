package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BloodRequest
import com.example.data.model.HomeBannerConfig
import com.example.ui.components.BloodGroupMedallion
import com.example.ui.components.SemanticStatusBadge
import com.example.ui.theme.LocalAppSemanticColors
import com.example.util.GeoUtils
import com.example.util.SafeUrlValidator

@Composable
fun StatusMonitorCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isPositive: Boolean,
    actionLabel: String? = null,
    isOutlineAction: Boolean = false,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val semantic = LocalAppSemanticColors.current
    val containerColor = if (isPositive) semantic.successContainer else semantic.dangerContainer
    val borderColor = if (isPositive) semantic.successBorder else semantic.dangerBorder
    val accentColor = if (isPositive) semantic.onSuccessContainer else semantic.onDangerContainer

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (actionLabel != null && onActionClick != null) {
                if (isOutlineAction) {
                    OutlinedButton(
                        onClick = onActionClick,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                } else {
                    Button(
                        onClick = onActionClick,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeHeroBannerCard(
    homeBanner: HomeBannerConfig?,
    isAdmin: Boolean,
    onOpenAdmin: () -> Unit,
    onNavigateToCreateRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalAppSemanticColors.current

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                val clickUrl = homeBanner?.clickActionUrl
                if (!clickUrl.isNullOrBlank() && SafeUrlValidator.isValidHttpUrl(clickUrl)) {
                    SafeUrlValidator.openSafeWebUrl(context, clickUrl)
                } else {
                    onNavigateToCreateRequest()
                }
            }
            .testTag("home_hero_banner_card"),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(168.dp)
        ) {
            val bannerImgUrl = homeBanner?.imageUrl
            if (!bannerImgUrl.isNullOrBlank() && SafeUrlValidator.isValidHttpUrl(bannerImgUrl)) {
                AsyncImage(
                    model = bannerImgUrl.trim(),
                    contentDescription = homeBanner.title.ifBlank { "রক্তদান সচেতনতা ব্যানার" },
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    placeholder = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                    error = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628)
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_blood_hero_banner_1792682050628),
                    contentDescription = "রক্তদান সচেতনতা ব্যানার",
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
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                val title = homeBanner?.title?.ifBlank { null } ?: "জরুরি রক্তদানে এগিয়ে আসুন"
                val subtitle = homeBanner?.subtitle?.ifBlank { null }
                    ?: "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন"

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF1F5F9),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isAdmin) {
                Surface(
                    onClick = onOpenAdmin,
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xCC111827),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .heightIn(min = 36.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "ব্যানার পরিবর্তন করুন",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ব্যানার সম্পাদনা",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BloodRequestCard(
    request: BloodRequest,
    distanceKm: Double?,
    isCreator: Boolean,
    onWhatsAppClick: () -> Unit,
    onMarkFulfilled: () -> Unit,
    onCancelRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalAppSemanticColors.current

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, semantic.cardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    BloodGroupMedallion(
                        bloodGroup = request.bloodGroup,
                        size = 48.dp,
                        filled = true
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = request.patientName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${GeoUtils.toBengaliNumber(request.bagsCount)} ব্যাগ রক্ত প্রয়োজন",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (distanceKm != null) {
                    val (bgColor, fgColor, border, labelPrefix) = when {
                        distanceKm <= 5.0 -> QuadStyle(
                            semantic.successContainer,
                            semantic.onSuccessContainer,
                            semantic.successBorder,
                            "নিকটবর্তী"
                        )
                        distanceKm <= GeoUtils.ALERT_RADIUS_KM -> QuadStyle(
                            semantic.warningContainer,
                            semantic.onWarningContainer,
                            semantic.warningBorder,
                            "৩০ কিমির মধ্যে"
                        )
                        else -> QuadStyle(
                            semantic.subtleSurface,
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            semantic.cardBorder,
                            "দূরবর্তী"
                        )
                    }
                    SemanticStatusBadge(
                        text = "$labelPrefix (${GeoUtils.formatDistanceBengali(distanceKm)})",
                        icon = Icons.Rounded.NearMe,
                        containerColor = bgColor,
                        contentColor = fgColor,
                        borderColor = border
                    )
                }
            }

            if (!request.locationName.isNullOrBlank() || !request.reason.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = semantic.subtleSurface
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (!request.locationName.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = request.locationName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (!request.reason.isNullOrBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "কারণ: ${request.reason}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onWhatsAppClick,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("whatsapp_button_${request.requestId}"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = semantic.whatsappGreen,
                        contentColor = semantic.onWhatsappGreen
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "WhatsApp",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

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
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Directions,
                            contentDescription = "ম্যাপে পথনির্দেশ",
                            tint = semantic.onInfoContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "ম্যাপ",
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.onInfoContainer
                        )
                    }
                }
            }

            if (isCreator) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onMarkFulfilled,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = semantic.onSuccessContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "রক্ত পাওয়া গেছে",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.onSuccessContainer
                        )
                    }
                    OutlinedButton(
                        onClick = onCancelRequest,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = semantic.onDangerContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "বাতিল করুন",
                            style = MaterialTheme.typography.labelMedium,
                            color = semantic.onDangerContainer
                        )
                    }
                }
            }
        }
    }
}

private data class QuadStyle(
    val bg: Color,
    val fg: Color,
    val border: Color,
    val label: String
)
