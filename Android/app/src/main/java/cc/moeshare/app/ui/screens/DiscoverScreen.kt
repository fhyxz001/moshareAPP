package cc.moeshare.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.components.BottomPagerBar
import cc.moeshare.app.ui.components.NoticeCard
import cc.moeshare.app.ui.components.PinnedThreadsBanner
import cc.moeshare.app.ui.components.ScrollToTopPill
import cc.moeshare.app.ui.components.ThreadListCard
import cc.moeshare.app.ui.components.ThreadListSkeleton
import cc.moeshare.app.ui.components.ThreadWaterfallCard
import cc.moeshare.app.ui.components.ThreadWaterfallSkeleton
import cc.moeshare.app.ui.components.ViewModeToggleChip
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.staggeredEntrance
import cc.moeshare.app.ui.viewmodel.DiscoverViewModel
import cc.moeshare.app.ui.viewmodel.FeedChannel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    viewModel: DiscoverViewModel,
    viewMode: ThreadViewMode,
    onToggleViewMode: () -> Unit,
    onThreadClick: (ThreadItem) -> Unit,
    onOpenWebClick: (url: String, title: String) -> Unit
) {
    val c = MoeTheme.colors
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val gridListState = rememberLazyGridState()
    val staggeredState = rememberLazyStaggeredGridState()

    val showScrollTop by remember(viewMode) {
        derivedStateOf {
            if (viewMode == ThreadViewMode.WATERFALL) {
                staggeredState.firstVisibleItemIndex > 3
            } else {
                gridListState.firstVisibleItemIndex > 3
            }
        }
    }

    LaunchedEffect(state.channel, state.currentPage, state.items.firstOrNull()?.tid) {
        if (state.items.isNotEmpty()) {
            gridListState.scrollToItem(0)
            staggeredState.scrollToItem(0)
        }
    }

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
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "发现广场",
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    ViewModeToggleChip(
                        viewMode = viewMode,
                        onToggle = onToggleViewMode
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { onOpenWebClick(state.channel.url, state.channel.label) },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "原网页",
                            tint = c.textPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(FeedChannel.entries) { ch ->
                        val selected = state.channel == ch
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.selectChannel(ch) },
                            label = {
                                Text(
                                    text = ch.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.actionSoft,
                                selectedLabelColor = c.action,
                                containerColor = c.surfaceAlt,
                                labelColor = c.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = c.border,
                                selectedBorderColor = c.action.copy(alpha = 0.35f)
                            )
                        )
                    }
                }
                HorizontalDivider(color = c.border)
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize()
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val widthClass = ScreenWidthClass.fromWidth(maxWidth)
                    val pad = widthClass.pagePadding
                    val gap = widthClass.itemSpacing
                    val (pinnedItems, regularItems) = remember(state.items) {
                        state.items.partition { it.isAnnouncement || it.isSticky }
                    }

                    when {
                        state.isInitialLoading -> {
                            if (viewMode == ThreadViewMode.WATERFALL) {
                                ThreadWaterfallSkeleton()
                            } else {
                                ThreadListSkeleton()
                            }
                        }
                        state.items.isEmpty() && state.noticeMessage != null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(pad)
                            ) {
                                NoticeCard(
                                    message = state.noticeMessage ?: "",
                                    primaryButtonLabel = if (state.challengeUrl != null) "前往验证" else "网页登录 / 原网页",
                                    onPrimaryClick = {
                                        onOpenWebClick(
                                            state.challengeUrl ?: "https://moeshare.cc/login.php",
                                            state.channel.label
                                        )
                                    },
                                    onRetryClick = { viewModel.refresh() }
                                )
                            }
                        }
                        viewMode == ThreadViewMode.WATERFALL -> {
                            val cols = widthClass.waterfallColumns(maxWidth)
                            LazyVerticalStaggeredGrid(
                                state = staggeredState,
                                columns = StaggeredGridCells.Fixed(cols),
                                contentPadding = PaddingValues(pad),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalItemSpacing = gap,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (pinnedItems.isNotEmpty()) {
                                    item(key = "pinned_banner", span = StaggeredGridItemSpan.FullLine) {
                                        PinnedThreadsBanner(pinnedItems = pinnedItems, onItemClick = onThreadClick)
                                    }
                                }
                                staggeredItemsIndexed(regularItems, key = { _, it -> it.tid }) { idx, item ->
                                    ThreadWaterfallCard(
                                        item = item,
                                        coverImages = state.coverMap[item.tid] ?: item.previewImages,
                                        coverChecked = state.checkedTids.contains(item.tid),
                                        onRequestCover = viewModel::requestCover,
                                        onClick = { onThreadClick(item) },
                                        modifier = Modifier.staggeredEntrance(item.tid, idx)
                                    )
                                }
                            }
                        }
                        else -> {
                            val cols = widthClass.threadListColumns(maxWidth)
                            LazyVerticalGrid(
                                state = gridListState,
                                columns = GridCells.Fixed(cols),
                                contentPadding = PaddingValues(pad),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalArrangement = Arrangement.spacedBy(gap),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (pinnedItems.isNotEmpty()) {
                                    item(key = "pinned_banner", span = { GridItemSpan(maxLineSpan) }) {
                                        PinnedThreadsBanner(pinnedItems = pinnedItems, onItemClick = onThreadClick)
                                    }
                                }
                                itemsIndexed(regularItems, key = { _, it -> it.tid }) { idx, item ->
                                    ThreadListCard(
                                        item = item,
                                        onClick = { onThreadClick(item) },
                                        modifier = Modifier.staggeredEntrance(item.tid, idx)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            ScrollToTopPill(
                visible = showScrollTop && state.items.isNotEmpty(),
                onClick = {
                    scope.launch {
                        if (viewMode == ThreadViewMode.WATERFALL) {
                            staggeredState.animateScrollToItem(0)
                        } else {
                            gridListState.animateScrollToItem(0)
                        }
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(14.dp)
            )
        }

        if (state.items.isNotEmpty() && state.totalPages > 1) {
            BottomPagerBar(
                currentPage = state.currentPage,
                totalPages = state.totalPages,
                onPrevPage = { if (state.currentPage > 1) viewModel.loadPage(state.currentPage - 1) },
                onNextPage = { if (state.currentPage < state.totalPages) viewModel.loadPage(state.currentPage + 1) },
                onJumpPage = { p -> viewModel.loadPage(p) }
            )
        }
    }
}
