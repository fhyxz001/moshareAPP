package cc.moeshare.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.AppPreferences
import cc.moeshare.app.data.SavedThreadEntry
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale
import cc.moeshare.app.ui.theme.staggeredEntrance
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)
        val isCompact = widthClass.isCompact
        val pagePadding = widthClass.pagePadding
        val itemSpacing = widthClass.itemSpacing
        val gridCols = widthClass.threadListColumns(maxWidth)

        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = c.header) {
                Column {
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .fillMaxWidth()
                            .padding(horizontal = if (isCompact) 2.dp else 6.dp, vertical = 8.dp),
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
                            text = "我的书架",
                            color = c.textPrimary,
                            style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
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
                        contentColor = c.action,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                                color = c.accent
                            )
                        }
                    ) {
                        Tab(
                            unselectedContentColor = c.textMuted,
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("收藏 (${bookmarks.size})") }
                        )
                        Tab(
                            unselectedContentColor = c.textMuted,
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
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selectedTab == 0) "暂无收藏的帖子，在帖子详情页右上角可点击收藏" else "暂无阅读历史记录",
                        color = c.textMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridCols),
                        contentPadding = PaddingValues(pagePadding),
                        horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                        verticalArrangement = Arrangement.spacedBy(itemSpacing),
                        modifier = Modifier
                            .widthIn(max = if (gridCols == 1) 760.dp else 1080.dp)
                            .fillMaxSize()
                    ) {
                        itemsIndexed(currentList, key = { _, e -> "${selectedTab}_${e.tid}" }) { idx, entry ->
                            SavedThreadRow(
                                entry = entry,
                                showRemoveBookmark = selectedTab == 0,
                                onRemoveBookmark = { prefs.removeBookmark(entry.tid) },
                                onClick = { onThreadClick(entry.tid, entry.title) },
                                modifier = Modifier.staggeredEntrance(
                                    key = "${selectedTab}_${entry.tid}",
                                    index = idx
                                )
                            )
                        }
                    }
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val dateStr = remember(entry.savedAtMillis) {
        if (entry.savedAtMillis <= 0L) "" else {
            SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(entry.savedAtMillis))
        }
    }
    val interactionSource = remember { MutableInteractionSource() }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interactionSource, 0.975f),
        color = c.surface,
        shape = RoundedCornerShape(12.dp),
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
                        .size(width = 64.dp, height = 88.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.surfaceAlt)
                )
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (entry.boardName.isNotEmpty()) {
                    Text(entry.boardName, color = c.teal, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    text = entry.title,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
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
                    style = MaterialTheme.typography.bodySmall
                )
                entry.position?.let { position ->
                    Text(
                        "上次读到第 ${position.page} 页 · ${position.floorLabel}",
                        color = c.action,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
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
