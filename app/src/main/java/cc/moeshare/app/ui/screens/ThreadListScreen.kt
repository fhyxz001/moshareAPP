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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.components.BottomPagerBar
import cc.moeshare.app.ui.components.NoticeCard
import cc.moeshare.app.ui.components.ScrollToTopPill
import cc.moeshare.app.ui.components.PinnedThreadsBanner
import cc.moeshare.app.ui.components.ThreadListCard
import cc.moeshare.app.ui.components.ThreadListSkeleton
import cc.moeshare.app.ui.components.ThreadWaterfallCard
import cc.moeshare.app.ui.components.ThreadWaterfallSkeleton
import cc.moeshare.app.ui.components.ViewModeToggleChip
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.viewmodel.ThreadListViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadListScreen(
    viewModel: ThreadListViewModel,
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
    val listState = rememberLazyListState()
    val gridState = rememberLazyStaggeredGridState()

    val showScrollTop by remember(viewMode) {
        derivedStateOf {
            if (viewMode == ThreadViewMode.WATERFALL) {
                gridState.firstVisibleItemIndex > 3
            } else {
                listState.firstVisibleItemIndex > 3
            }
        }
    }

    LaunchedEffect(state.currentBaseUrl, state.currentPage, state.threads.firstOrNull()?.tid) {
        if (state.threads.isNotEmpty() || state.subBoards.isNotEmpty()) {
            listState.scrollToItem(0)
            gridState.scrollToItem(0)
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
                        text = state.boardTitle,
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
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

                if (state.filters.isNotEmpty()) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(state.filters) { f ->
                            FilterChip(
                                selected = f.selected,
                                onClick = { viewModel.selectFilter(f.url) },
                                label = { Text(f.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = c.orangeSoft,
                                    selectedLabelColor = c.orange,
                                    containerColor = c.surfaceAlt,
                                    labelColor = c.textSecondary
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = f.selected,
                                    borderColor = c.border,
                                    selectedBorderColor = c.orange.copy(alpha = 0.35f)
                                )
                            )
                        }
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
                when {
                    state.isInitialLoading -> {
                        if (viewMode == ThreadViewMode.WATERFALL) {
                            ThreadWaterfallSkeleton()
                        } else {
                            ThreadListSkeleton()
                        }
                    }
                    state.threads.isEmpty() && state.subBoards.isEmpty() && state.noticeMessage != null -> {
                        Box(modifier = Modifier.padding(14.dp)) {
                            NoticeCard(
                                message = state.noticeMessage ?: "",
                                primaryButtonLabel = if (state.challengeUrl != null) "前往验证" else "网页登录 / 原网页打开",
                                onPrimaryClick = {
                                    onOpenWebClick(
                                        state.challengeUrl ?: state.currentBaseUrl,
                                        state.boardTitle
                                    )
                                },
                                onRetryClick = { viewModel.refresh() }
                            )
                        }
                    }
                    viewMode == ThreadViewMode.WATERFALL -> {
                        val pinnedThreads = remember(state.threads) { state.threads.filter { it.isAnnouncement || it.isSticky } }
                        val regularThreads = remember(state.threads) { state.threads.filterNot { it.isAnnouncement || it.isSticky } }
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val cols = when {
                                maxWidth >= 960.dp -> 4
                                maxWidth >= 600.dp -> 3
                                else -> 2
                            }
                            LazyVerticalStaggeredGrid(
                                state = gridState,
                                columns = StaggeredGridCells.Fixed(cols),
                                contentPadding = PaddingValues(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalItemSpacing = 8.dp,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (state.subBoards.isNotEmpty()) {
                                    item(span = StaggeredGridItemSpan.FullLine, key = "sub_boards") {
                                        SubBoardsStrip(
                                            subBoards = state.subBoards,
                                            onSubBoardClick = onSubBoardClick
                                        )
                                    }
                                }
                                if (pinnedThreads.isNotEmpty()) {
                                    item(span = StaggeredGridItemSpan.FullLine, key = "pinned_banner") {
                                        PinnedThreadsBanner(
                                            pinnedItems = pinnedThreads,
                                            onItemClick = onThreadClick
                                        )
                                    }
                                }
                                items(regularThreads, key = { it.tid }) { item ->
                                    ThreadWaterfallCard(
                                        item = item,
                                        coverImages = state.coverMap[item.tid] ?: item.previewImages,
                                        coverChecked = state.checkedTids.contains(item.tid),
                                        onRequestCover = viewModel::requestCover,
                                        onClick = { onThreadClick(item) }
                                    )
                                }
                            }
                        }
                    }
                    else -> {
                        val pinnedThreads = remember(state.threads) { state.threads.filter { it.isAnnouncement || it.isSticky } }
                        val regularThreads = remember(state.threads) { state.threads.filterNot { it.isAnnouncement || it.isSticky } }
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (state.subBoards.isNotEmpty()) {
                                item(key = "sub_boards") {
                                    SubBoardsStrip(
                                        subBoards = state.subBoards,
                                        onSubBoardClick = onSubBoardClick
                                    )
                                }
                            }
                            if (pinnedThreads.isNotEmpty()) {
                                item(key = "pinned_banner") {
                                    PinnedThreadsBanner(
                                        pinnedItems = pinnedThreads,
                                        onItemClick = onThreadClick
                                    )
                                }
                            }
                            items(regularThreads, key = { it.tid }) { item ->
                                ThreadListCard(
                                    item = item,
                                    coverImages = state.coverMap[item.tid] ?: item.previewImages,
                                    coverChecked = state.checkedTids.contains(item.tid),
                                    onRequestCover = viewModel::requestCover,
                                    onClick = { onThreadClick(item) }
                                )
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
                            gridState.animateScrollToItem(0)
                        } else {
                            listState.animateScrollToItem(0)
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
    onSubBoardClick: (ForumBoard) -> Unit
) {
    val c = MoeTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "子版块",
            color = c.textSecondary,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(start = 4.dp)
        )
        for (sub in subBoards) {
            BoardCard(
                board = sub,
                isGeneralCategory = true,
                onClick = { onSubBoardClick(sub) }
            )
        }
    }
}
