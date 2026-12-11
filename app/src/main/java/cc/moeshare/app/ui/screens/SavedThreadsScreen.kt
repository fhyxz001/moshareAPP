package cc.moeshare.app.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkRemove
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.SavedThreadEntry
import cc.moeshare.app.ui.components.MoePillBadge
import cc.moeshare.app.ui.theme.MoeTheme
import coil.compose.AsyncImage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SavedThreadsScreen(
    prefs: AppPreferences,
    initialTab: Int,
    onBackClick: () -> Unit,
    onThreadClick: (tid: String, title: String) -> Unit
) {
    val c = MoeTheme.colors
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val bookmarks by prefs.bookmarks.collectAsState()
    val history by prefs.readingHistory.collectAsState()

    val currentList = if (selectedTab == 0) bookmarks else history

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        Surface(color = c.header) {
            Column {
                Row(
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            tint = c.textPrimary
                        )
                    }
                    Text(
                        text = "我的足迹与收藏",
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedTab == 1 && history.isNotEmpty()) {
                        TextButton(onClick = prefs::clearReadingHistory) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("清空历史", color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = c.header,
                    contentColor = c.orange,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = c.orange
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("收藏 (${bookmarks.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("历史 (${history.size})") }
                    )
                }
                HorizontalDivider(color = c.border)
            }
        }

        if (currentList.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (selectedTab == 0) "暂无收藏的帖子，在帖子详情页右上角可点击收藏" else "暂无阅读历史记录",
                    color = c.textMuted,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .navigationBarsPadding()
            ) {
                items(currentList, key = { "${selectedTab}_${it.tid}" }) { entry ->
                    SavedThreadRow(
                        entry = entry,
                        showRemoveBookmark = selectedTab == 0,
                        onRemoveBookmark = { prefs.removeBookmark(entry.tid) },
                        onClick = { onThreadClick(entry.tid, entry.title) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedThreadRow(
    entry: SavedThreadEntry,
    showRemoveBookmark: Boolean,
    onRemoveBookmark: () -> Unit,
    onClick: () -> Unit
) {
    val c = MoeTheme.colors
    val dateStr = remember(entry.savedAtMillis) {
        if (entry.savedAtMillis <= 0L) "" else {
            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(entry.savedAtMillis))
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = c.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (entry.coverUrl.isNotEmpty()) {
                AsyncImage(
                    model = entry.coverUrl,
                    contentDescription = entry.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 58.dp, height = 74.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surfaceAlt)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (entry.boardName.isNotEmpty()) {
                    MoePillBadge(entry.boardName, c.tealSoft, c.teal)
                }
                Text(
                    text = entry.title,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (entry.author.isNotEmpty()) append(entry.author)
                        if (dateStr.isNotEmpty()) {
                            if (isNotEmpty()) append(" · ")
                            append(dateStr)
                        }
                    }.ifEmpty { "TID #${entry.tid}" },
                    color = c.textMuted,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            if (showRemoveBookmark) {
                IconButton(onClick = onRemoveBookmark) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkRemove,
                        contentDescription = "取消收藏",
                        tint = c.textMuted
                    )
                }
            }
        }
    }
}
