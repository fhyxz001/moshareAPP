package cc.moeshare.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.data.SiteStats
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.ui.components.MoeBrandMark
import cc.moeshare.app.ui.components.MoePillBadge
import cc.moeshare.app.ui.components.NoticeCard
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.viewmodel.BoardsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardsScreen(
    viewModel: BoardsViewModel,
    onBoardClick: (ForumBoard) -> Unit,
    onAnnouncementClick: (ThreadItem) -> Unit,
    onQuickSearchClick: () -> Unit,
    onSessionPillClick: () -> Unit,
    onOpenWebClick: (url: String, title: String) -> Unit
) {
    val c = MoeTheme.colors
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        // Top Header
        Surface(color = c.header) {
            Column {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MoeBrandMark(size = 30.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "萌享",
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "MoeShare",
                        color = c.textMuted,
                        style = MaterialTheme.typography.bodySmall
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    // Session Status Pill
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onSessionPillClick),
                        color = if (state.isLoggedIn) c.orangeSoft else c.surfaceAlt,
                        border = BorderStroke(1.dp, if (state.isLoggedIn) c.orange.copy(alpha = 0.28f) else c.border),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (state.isLoggedIn) c.orange else c.textMuted)
                            )
                            Text(
                                text = if (state.isLoggedIn) state.username else "访客模式",
                                color = if (state.isLoggedIn) c.orange else c.textSecondary,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(4.dp))

                    IconButton(
                        onClick = { onOpenWebClick("https://moeshare.cc/", "萌享网页版") },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "打开原网页",
                            tint = c.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                HorizontalDivider(color = c.border)
            }
        }

        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = { viewModel.refresh() },
            modifier = Modifier.weight(1f)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val columns = when {
                    maxWidth >= 840.dp -> 3
                    maxWidth >= 420.dp -> 2
                    else -> 1
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Quick Search Bar Entry
                    item(key = "quick_search") {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onQuickSearchClick),
                            color = c.surface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, c.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = c.orange,
                                    modifier = Modifier.size(19.dp)
                                )
                                Text(
                                    text = "搜索漫画、汉化发布或作者...",
                                    color = c.textMuted,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                MoePillBadge(
                                    text = "简繁搜索",
                                    containerColor = c.surfaceAlt,
                                    contentColor = c.textSecondary
                                )
                            }
                        }
                    }

                    // Challenge / Error Banner if triggered
                    if (state.challengeUrl != null || state.errorMessage != null) {
                        item(key = "notice") {
                            NoticeCard(
                                message = state.errorMessage ?: "触发 Cloudflare 验证，完成验证后即可自动同步数据",
                                primaryButtonLabel = if (state.challengeUrl != null) "前往验证" else "原网页查看",
                                onPrimaryClick = {
                                    onOpenWebClick(state.challengeUrl ?: "https://moeshare.cc/", "安全验证")
                                    viewModel.dismissChallenge()
                                },
                                onRetryClick = { viewModel.refresh() }
                            )
                        }
                    }

                    // Site Stats Strip
                    if (state.stats.todayPosts != "-" || state.stats.totalTopics != "-") {
                        item(key = "site_stats") {
                            SiteStatsStrip(stats = state.stats)
                        }
                    }

                    // Site Announcements
                    if (state.announcements.isNotEmpty()) {
                        item(key = "announcements") {
                            AnnouncementBanner(
                                announcements = state.announcements,
                                onClick = onAnnouncementClick
                            )
                        }
                    }

                    // Guest Welcome CTA Banner
                    if (!state.isLoggedIn) {
                        item(key = "guest_cta") {
                            Surface(
                                color = c.tealSoft.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, c.teal.copy(alpha = 0.28f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        tint = c.teal,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "当前为访客模式",
                                            color = c.textPrimary,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "登录账号或通过安全验证后可浏览全部漫画版块",
                                            color = c.textSecondary,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
                                        )
                                    }
                                    Button(
                                        onClick = onSessionPillClick,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = c.teal,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text("登录", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    // Categorized Boards
                    for (category in state.categories) {
                        item(key = "cat_${category.id}") {
                            Row(
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp, start = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(17.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (category.id == "8") c.teal else c.orange)
                                )
                                Text(
                                    text = category.title,
                                    color = c.textPrimary,
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${category.boards.size} 个版块",
                                    color = c.textMuted,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
                                )
                            }
                        }

                        val chunked = category.boards.chunked(columns)
                        items(
                            count = chunked.size,
                            key = { rowIdx -> "row_${category.id}_$rowIdx" }
                        ) { rowIdx ->
                            val rowBoards = chunked[rowIdx]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (board in rowBoards) {
                                    BoardCard(
                                        board = board,
                                        isGeneralCategory = category.id == "8",
                                        onClick = { onBoardClick(board) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                repeat(columns - rowBoards.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    item(key = "bottom_pad") {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SiteStatsStrip(stats: SiteStats) {
    val c = MoeTheme.colors
    Surface(
        color = c.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatMiniCell("今日发帖", stats.todayPosts, c.orange, Modifier.weight(1f))
            StatMiniCell("昨日发帖", stats.yesterdayPosts, c.teal, Modifier.weight(1f))
            StatMiniCell("总主题", stats.totalTopics, c.textPrimary, Modifier.weight(1f))
            StatMiniCell("当前在线", stats.onlineUsers, c.digest, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatMiniCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = accent,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            color = c.textMuted,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
        )
    }
}

@Composable
private fun AnnouncementBanner(
    announcements: List<ThreadItem>,
    onClick: (ThreadItem) -> Unit
) {
    val c = MoeTheme.colors
    var activeIndex by remember(announcements) { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, announcements.lastIndex)
    val active = announcements[safeIndex]

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick(active) },
        color = c.orangeSoft.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.orange.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = c.orange,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = active.title,
                color = c.textPrimary,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (announcements.size > 1) {
                Surface(
                    color = c.surface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { activeIndex = (safeIndex + 1) % announcements.size }
                ) {
                    Text(
                        text = "${safeIndex + 1}/${announcements.size} 下一条",
                        color = c.orange,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = c.orange,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun BoardCard(
    board: ForumBoard,
    isGeneralCategory: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val accentBg = if (isGeneralCategory) c.tealSoft else c.orangeSoft
    val accentFg = if (isGeneralCategory) c.teal else c.orange

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = c.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = board.name.firstOrNull()?.toString() ?: "漫",
                    color = accentFg,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = board.name,
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    when {
                        board.requiresLogin -> {
                            Surface(
                                color = c.surfaceAlt,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = c.textMuted,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = "登录",
                                        color = c.textMuted,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                        board.todayCount.isNotEmpty() && board.todayCount != "0" -> {
                            MoePillBadge(
                                text = "今日 +${board.todayCount}",
                                containerColor = c.orangeSoft,
                                contentColor = c.orange
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = board.description.ifEmpty { "点击进入版块浏览主题" },
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (board.lastPostTitle.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val timeSuffix = if (board.lastPostTime.isNotEmpty()) " (${board.lastPostTime})" else ""
                    Text(
                        text = "最新 · ${board.lastPostTitle}$timeSuffix",
                        color = c.link,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = c.textMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
