package cc.moeshare.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Visibility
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale
import coil.compose.SubcomposeAsyncImage

@Composable
fun ThreadListCard(
    item: ThreadItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val interaction = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction),
        onClick = onClick,
        interactionSource = interaction,
        shadowElevation = 1.dp,
        color = c.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.7.dp, c.border)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val section = listOf(item.boardName, item.categoryTag)
                .filter { it.isNotBlank() }.distinct().joinToString("  /  ")
            if (section.isNotEmpty() || item.isAnnouncement || item.isSticky || item.isDigest || item.hasImage) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        item.isAnnouncement -> MoePillBadge("公告", c.stickySoft, c.sticky)
                        item.isSticky -> MoePillBadge("置顶", c.actionSoft, c.action)
                        item.isDigest -> MoePillBadge("精华", c.digestSoft, c.digest)
                        item.hasImage -> MoePillBadge("图文", c.surfaceAlt, c.textSecondary)
                    }
                    if (section.isNotEmpty()) {
                        Text(section, color = c.teal, style = MaterialTheme.typography.labelMedium,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Text(item.title, color = c.textPrimary, style = MaterialTheme.typography.titleMedium,
                maxLines = 3, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val byline = listOf(item.author.ifBlank { "MoeShare" }, item.lastTime.ifBlank { item.authorDate })
                    .filter { it.isNotBlank() }.joinToString(" · ")
                Text(byline, modifier = Modifier.weight(1f), color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (item.replies.isNotEmpty() && item.replies != "0") {
                    Icon(Icons.Outlined.ChatBubbleOutline, "回复", Modifier.size(14.dp), tint = c.textMuted)
                    Text(item.replies, color = c.textMuted, style = MaterialTheme.typography.bodySmall)
                }
                if (item.views.isNotEmpty() && item.views != "0") {
                    Icon(Icons.Outlined.Visibility, "浏览", Modifier.size(15.dp), tint = c.textMuted)
                    Text(item.views, color = c.textMuted, style = MaterialTheme.typography.bodySmall)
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
    val interaction = remember { MutableInteractionSource() }
    val placeholderRatio = 0.76f

    var imageFailed by remember(item.tid, coverImages) { mutableStateOf(false) }
    var imageLoaded by remember(item.tid, coverImages) { mutableStateOf(false) }
    var resolvedRatio by remember(item.tid, coverImages) { mutableFloatStateOf(placeholderRatio) }

    val animatedRatio by animateFloatAsState(
        targetValue = resolvedRatio,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "cover_ratio"
    )
    val coverAlpha by animateFloatAsState(
        targetValue = if (imageLoaded) 1f else 0.2f,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "cover_alpha"
    )
    val coverScale by animateFloatAsState(
        targetValue = if (imageLoaded) 1f else 1.035f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "cover_scale"
    )
    LaunchedEffect(item.tid, coverChecked) {
        if (!item.isAnnouncement && !coverChecked) {
            onRequestCover(item)
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction),
        onClick = onClick,
        interactionSource = interaction,
        shadowElevation = 1.dp,
        color = c.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.7.dp, c.border)
    ) {
        Column(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            )
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                when {
                    coverImages.isNotEmpty() && !imageFailed -> {
                        SubcomposeAsyncImage(
                            model = coverImages.first(),
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            onSuccess = { state ->
                                imageLoaded = true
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
                                    shape = RoundedCornerShape(12.dp)
                                )
                            },
                            error = {
                                LaunchedEffect(Unit) { imageFailed = true }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(animatedRatio)
                                .graphicsLayer {
                                    alpha = coverAlpha
                                    scaleX = coverScale
                                    scaleY = coverScale
                                }
                        )
                    }
                    !coverChecked && !item.isAnnouncement -> {
                        ShimmerBox(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(placeholderRatio),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                }

                if (coverImages.size > 1 && !imageFailed) {
                    Surface(
                        color = Color(0xD0344054),
                        shape = RoundedCornerShape(5.dp),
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
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val section = item.categoryTag.ifBlank { item.boardName }
                val marker = when {
                    item.isAnnouncement -> "公告"
                    item.isSticky -> "置顶"
                    item.isDigest -> "精华"
                    else -> ""
                }
                val heading = listOf(marker, section).filter { it.isNotBlank() }.joinToString(" · ")
                if (heading.isNotEmpty()) {
                    Text(heading, color = c.teal, style = MaterialTheme.typography.labelMedium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(item.title, color = c.textPrimary, style = MaterialTheme.typography.titleSmall,
                    maxLines = if (imageLoaded) 3 else 5, overflow = TextOverflow.Ellipsis)
                if (item.author.isNotBlank()) {
                    Text(item.author, color = c.textMuted, style = MaterialTheme.typography.bodySmall,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun ThreadListSkeleton(modifier: Modifier = Modifier) {
    val c = MoeTheme.colors
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wClass = ScreenWidthClass.fromWidth(maxWidth)
        val cols = wClass.threadListColumns(maxWidth)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(wClass.pagePadding),
            verticalArrangement = Arrangement.spacedBy(wClass.itemSpacing)
        ) {
            repeat(4) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(wClass.itemSpacing)
                ) {
                    repeat(cols) {
                        Surface(
                            color = c.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.7.dp, c.border),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ShimmerBox(modifier = Modifier.size(width = 68.dp, height = 18.dp))
                                ShimmerBox(modifier = Modifier.fillMaxWidth().height(16.dp))
                                ShimmerBox(modifier = Modifier.fillMaxWidth(0.68f).height(16.dp))
                                ShimmerBox(modifier = Modifier.size(width = 120.dp, height = 12.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThreadWaterfallSkeleton(modifier: Modifier = Modifier) {
    val c = MoeTheme.colors
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val wClass = ScreenWidthClass.fromWidth(maxWidth)
        val cols = wClass.waterfallColumns(maxWidth)
        val heights = remember { listOf(185.dp, 220.dp, 165.dp, 200.dp) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(wClass.pagePadding),
            horizontalArrangement = Arrangement.spacedBy(wClass.itemSpacing)
        ) {
            repeat(cols) { col ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(wClass.itemSpacing)
                ) {
                    repeat(3) { row ->
                        val h = heights[(col + row) % heights.size]
                        Surface(
                            color = c.surface,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.7.dp, c.border)
                        ) {
                            Column {
                                ShimmerBox(
                                    modifier = Modifier.fillMaxWidth().height(h),
                                    shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)
                                )
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(13.dp))
                                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.62f).height(13.dp))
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
fun PinnedThreadsBanner(
    pinnedItems: List<ThreadItem>,
    onItemClick: (ThreadItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pinnedItems.isEmpty()) return
    val c = MoeTheme.colors
    var expanded by rememberSaveable { mutableStateOf(false) }
    val arrowRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "pinned_arrow"
    )
    val headerInteraction = remember { MutableInteractionSource() }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.7.dp, c.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = { expanded = !expanded },
                interactionSource = headerInteraction,
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(headerInteraction, 0.985f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = c.accent,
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
                        imageVector = Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "收起" else "展开",
                        tint = c.textMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(arrowRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(200)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    pinnedItems.forEachIndexed { index, item ->
                        HorizontalDivider(color = c.border, thickness = 0.5.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                item.isAnnouncement -> MoePillBadge("公告", c.stickySoft, c.sticky)
                                item.isSticky -> MoePillBadge("置顶", c.actionSoft, c.action)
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
