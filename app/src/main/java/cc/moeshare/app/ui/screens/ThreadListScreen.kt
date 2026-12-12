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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.ForumBoard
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
import cc.moeshare.app.ui.viewmodel.ThreadListViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadListScreen(
    viewModel: ThreadListViewModel,
    onNeedLogin: () -> Unit,
    viewMode: ThreadViewMode,
    onToggleViewMode: () -> Unit,
    onBackClick: () -> Unit,
    onSubBoardClick: (ForumBoard) -> Unit,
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

    LaunchedEffect(state.currentBaseUrl, state.currentPage, state.threads.firstOrNull()?.tid) {
        if (state.threads.isNotEmpty() || state.subBoards.isNotEmpty()) {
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
                        text = state.boardTitle.replace("[切换到窄版]", "").replace("切换到窄版", "").trim(),
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    ViewModeToggleChip(
                        viewMode = viewMode,
                        onToggle = onToggleViewMode
                    )
                    IconButton(
                        onClick = { onOpenWebClick(state.currentBaseUrl, state.boardTitle) }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = "原网页",
                            tint = c.textPrimary,
                            modifier = Modifier.size(20.dp)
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
                    val (pinnedItems, regularItems) = remember(state.threads) {
                        state.threads.partition { it.isAnnouncement || it.isSticky }
                    }

                    when {
                        state.isInitialLoading -> {
                            if (viewMode == ThreadViewMode.WATERFALL) {
                                ThreadWaterfallSkeleton()
                            } else {
                                ThreadListSkeleton()
                            }
                        }
                        state.threads.isEmpty() && state.subBoards.isEmpty() && state.noticeMessage != null -> {
                            Box(modifier = Modifier.padding(pad)) {
                                NoticeCard(
                                    message = if (state.challengeUrl != null) "请完成安全验证以继续浏览" else state.noticeMessage.orEmpty(),
                                    primaryButtonLabel = if (state.challengeUrl != null) "安全验证" else "登录萌享",
                                    onPrimaryClick = onNeedLogin,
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
                                if (state.subBoards.isNotEmpty()) {
                                    item(span = StaggeredGridItemSpan.FullLine, key = "sub_boards") {
                                        SubBoardsStrip(
                                            subBoards = state.subBoards,
                                            columns = widthClass.boardColumns,
                                            spacing = gap,
                                            onSubBoardClick = onSubBoardClick
                                        )
                                    }
                                }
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
                                if (state.subBoards.isNotEmpty()) {
                                    item(span = { GridItemSpan(cols) }, key = "sub_boards") {
                                        SubBoardsStrip(
                                            subBoards = state.subBoards,
                                            columns = widthClass.boardColumns,
                                            spacing = gap,
                                            onSubBoardClick = onSubBoardClick
                                        )
                                    }
                                }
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
                visible = showScrollTop && state.threads.isNotEmpty(),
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

        BottomPagerBar(
            currentPage = state.currentPage,
            totalPages = state.totalPages,
            onPrevPage = { if (state.currentPage > 1) viewModel.loadPage(state.currentPage - 1) },
            onNextPage = { if (state.currentPage < state.totalPages) viewModel.loadPage(state.currentPage + 1) },
            onJumpPage = { p -> viewModel.loadPage(p) }
        )
    }
}

@Composable
private fun SubBoardsStrip(
    subBoards: List<ForumBoard>,
    columns: Int,
    spacing: androidx.compose.ui.unit.Dp,
    onSubBoardClick: (ForumBoard) -> Unit
) {
    val c = MoeTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        Text(
            text = "子版块",
            color = c.textSecondary,
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(start = 4.dp)
        )
        for (rowBoards in subBoards.chunked(columns)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing)
            ) {
                for (sub in rowBoards) {
                    BoardCard(
                        board = sub,
                        isGeneralCategory = true,
                        onClick = { onSubBoardClick(sub) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(columns - rowBoards.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
