package cc.moeshare.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.ui.theme.MoeTheme
import coil.compose.SubcomposeAsyncImage
import kotlin.math.abs

@Composable
fun ThreadListCard(
    item: ThreadItem,
    coverImages: List<String>,
    coverChecked: Boolean = true,
    onRequestCover: (ThreadItem) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    LaunchedEffect(item.tid, coverChecked) {
        if (!item.isAnnouncement && !coverChecked && coverImages.isEmpty()) {
            onRequestCover(item)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = c.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            val hasTopBadges = item.isAnnouncement || item.isSticky || item.isDigest || item.hasImage ||
                item.categoryTag.isNotEmpty() || item.boardName.isNotEmpty()
            if (hasTopBadges) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    when {
                        item.isAnnouncement -> MoePillBadge("公告", c.stickySoft, c.sticky)
                        item.isSticky -> MoePillBadge("置顶", c.orangeSoft, c.orange)
                        item.isDigest -> MoePillBadge("精华", c.digestSoft, c.digest)
                        item.hasImage -> MoePillBadge("图文", c.tealSoft, c.teal)
                    }
                    if (item.categoryTag.isNotEmpty()) {
                        MoePillBadge(item.categoryTag, c.tealSoft, c.teal)
                    }
                    if (item.boardName.isNotEmpty()) {
                        MoePillBadge(item.boardName, c.surfaceAlt, c.textSecondary)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = item.title,
                color = c.textPrimary,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (coverImages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                val shown = coverImages.take(3)
                if (shown.size == 1) {
                    SubcomposeAsyncImage(
                        model = shown[0],
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        loading = {
                            ShimmerBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(176.dp),
                                shape = RoundedCornerShape(12.dp)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (url in shown) {
                            SubcomposeAsyncImage(
                                model = url,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                loading = {
                                    ShimmerBox(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(112.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(112.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(11.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val authorName = item.author.ifEmpty { "MoeShare" }
                val initial = authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "M"
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(c.tealSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        color = c.teal,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(7.dp))

                val timeStr = item.lastTime.ifEmpty { item.authorDate }
                Text(
                    text = if (timeStr.isNotEmpty()) "$authorName · $timeStr" else authorName,
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                val showStats = (item.replies.isNotEmpty() && item.replies != "0") ||
                    (item.views.isNotEmpty() && item.views != "0")
                if (showStats) {
                    Surface(
                        color = c.surfaceAlt,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (item.replies.isNotEmpty() && item.replies != "0") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = c.textSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = item.replies,
                                        color = c.textSecondary,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            if (item.views.isNotEmpty() && item.views != "0") {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Visibility,
                                        contentDescription = null,
                                        tint = c.textMuted,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = item.views,
                                        color = c.textMuted,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThreadWaterfallCard(
    item: ThreadItem,
    coverImages: List<String>,
    coverChecked: Boolean,
    onRequestCover: (ThreadItem) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val aspectRatios = remember { floatArrayOf(0.72f, 0.82f, 0.68f, 0.92f, 0.76f) }
    val placeholderRatio = aspectRatios[abs(item.tid.hashCode()) % aspectRatios.size]

    var imageFailed by remember(item.tid, coverImages) { mutableStateOf(false) }
    var resolvedRatio by remember(item.tid, coverImages) { mutableFloatStateOf(placeholderRatio) }

    LaunchedEffect(item.tid, coverChecked) {
        if (!item.isAnnouncement && !coverChecked) {
            onRequestCover(item)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = c.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth()) {
                when {
                    coverImages.isNotEmpty() && !imageFailed -> {
                        SubcomposeAsyncImage(
                            model = coverImages.first(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            onSuccess = { state ->
                                val d = state.result.drawable
                                val w = d.intrinsicWidth
                                val h = d.intrinsicHeight
                                if (w > 0 && h > 0) {
                                    resolvedRatio = (w.toFloat() / h.toFloat()).coerceIn(0.62f, 1.48f)
                                }
                            },
                            loading = {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(placeholderRatio),
                                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                                )
                            },
                            error = {
                                LaunchedEffect(Unit) { imageFailed = true }
                                TypographicFallbackTile(item = item)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(resolvedRatio)
                                .clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
                        )
                    }
                    !coverChecked && !item.isAnnouncement -> {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(placeholderRatio),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        )
                    }
                    else -> {
                        TypographicFallbackTile(item = item)
                    }
                }

                // Floating top-left badge
                val topBadgeText = when {
                    item.isAnnouncement -> "公告"
                    item.isSticky -> "置顶"
                    item.isDigest -> "精华"
                    else -> null
                }
                if (topBadgeText != null) {
                    Surface(
                        color = Color(0xAA111827),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = topBadgeText,
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Multi-image pill
                if (coverImages.size > 1 && !imageFailed) {
                    Surface(
                        color = Color(0xAA111827),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "${coverImages.size}P",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val subTag = item.categoryTag.ifEmpty { item.boardName }
                if (subTag.isNotEmpty()) {
                    MoePillBadge(
                        text = subTag,
                        containerColor = c.tealSoft,
                        contentColor = c.teal
                    )
                }

                Text(
                    text = item.title,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleSmall.copy(lineHeight = 19.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val authorName = item.author.ifEmpty { "MoeShare" }
                    val initial = authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "M"
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(c.orangeSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            color = c.orange,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = authorName,
                        color = c.textSecondary,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (item.replies.isNotEmpty() && item.replies != "0") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = c.textMuted,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = item.replies,
                                color = c.textMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TypographicFallbackTile(item: ThreadItem) {
    val c = MoeTheme.colors
    val lightGradients = remember {
        listOf(
            listOf(Color(0xFFFFF3EC), Color(0xFFFFE5D6)),
            listOf(Color(0xFFECF9FC), Color(0xFFD7F2F9)),
            listOf(Color(0xFFF3F0FF), Color(0xFFE4DDFC)),
            listOf(Color(0xFFECFDF5), Color(0xFFD1FAE5))
        )
    }
    val darkGradients = remember {
        listOf(
            listOf(Color(0xFF281B18), Color(0xFF1A1625)),
            listOf(Color(0xFF132632), Color(0xFF111C2D)),
            listOf(Color(0xFF211C35), Color(0xFF14182C)),
            listOf(Color(0xFF132922), Color(0xFF111C2A))
        )
    }
    val palette = if (c.isDark) darkGradients else lightGradients
    val gradient = palette[abs(item.tid.hashCode()) % palette.size]

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .background(Brush.linearGradient(gradient))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val badge = item.categoryTag.ifEmpty {
                if (item.boardName.isNotEmpty()) item.boardName else "萌享主题"
            }
            MoePillBadge(
                text = badge,
                containerColor = c.surface.copy(alpha = 0.85f),
                contentColor = c.teal
            )
            Text(
                text = item.title,
                color = c.textPrimary,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp
                ),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ThreadListSkeleton(modifier: Modifier = Modifier) {
    val c = MoeTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        repeat(4) { idx ->
            Surface(
                color = c.surface,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ShimmerBox(modifier = Modifier.size(width = 68.dp, height = 18.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(16.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.68f).height(16.dp))
                    if (idx == 0) {
                        ShimmerBox(
                            modifier = Modifier.fillMaxWidth().height(136.dp),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                    ShimmerBox(modifier = Modifier.size(width = 120.dp, height = 12.dp))
                }
            }
        }
    }
}

@Composable
fun ThreadWaterfallSkeleton(modifier: Modifier = Modifier) {
    val c = MoeTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(185.dp, 225.dp, 160.dp).forEach { h ->
                Surface(
                    color = c.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, c.border)
                ) {
                    Column {
                        ShimmerBox(
                            modifier = Modifier.fillMaxWidth().height(h),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        )
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth().height(13.dp))
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.6f).height(13.dp))
                        }
                    }
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(220.dp, 165.dp, 195.dp).forEach { h ->
                Surface(
                    color = c.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, c.border)
                ) {
                    Column {
                        ShimmerBox(
                            modifier = Modifier.fillMaxWidth().height(h),
                            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
                        )
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            ShimmerBox(modifier = Modifier.fillMaxWidth().height(13.dp))
                            ShimmerBox(modifier = Modifier.fillMaxWidth(0.7f).height(13.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PinnedThreadsBanner(
    pinnedItems: List<ThreadItem>,
    onItemClick: (ThreadItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pinnedItems.isEmpty()) return
    val c = MoeTheme.colors
    var expanded by rememberSaveable { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = c.orange,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "公告与置顶 (${pinnedItems.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (expanded) "收起" else "展开",
                    style = MaterialTheme.typography.labelSmall,
                    color = c.textMuted
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = c.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    pinnedItems.forEachIndexed { index, item ->
                        HorizontalDivider(color = c.border, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                item.isAnnouncement -> MoePillBadge("公告", c.stickySoft, c.sticky)
                                item.isSticky -> MoePillBadge("置顶", c.orangeSoft, c.orange)
                            }
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
