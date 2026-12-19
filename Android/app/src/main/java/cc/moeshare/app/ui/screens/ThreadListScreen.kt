package cc.moeshare.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as rowItems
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cc.moeshare.app.MoeApp
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.data.TopicFilter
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
import cc.moeshare.app.ui.theme.pressScale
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

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)
        val isCompact = widthClass.isCompact
        val pad = widthClass.pagePadding
        val gap = widthClass.itemSpacing
        val boardCols = widthClass.boardGridColumns(maxWidth)
        val boardIconSize = widthClass.boardIconSize(boardCols, maxWidth)
        val isDenseBoard = isCompact || (boardCols >= 3 && maxWidth < 410.dp)
        val waterfallCols = widthClass.waterfallColumns(maxWidth)
        val listCols = widthClass.threadListColumns(maxWidth)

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
                        IconButton(
                            onClick = onBackClick,
                            modifier = Modifier.size(if (isCompact) 40.dp else 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                tint = c.textPrimary
                            )
                        }
                        Text(
                            text = state.boardTitle.replace("[切换到窄版]", "").replace("切换到窄版", "").trim(),
                            color = c.textPrimary,
                            style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 6.dp))
                        ViewModeToggleChip(
                            viewMode = viewMode,
                            onToggle = onToggleViewMode
                        )
                        IconButton(
                            onClick = { onOpenWebClick(state.currentBaseUrl, state.boardTitle) },
                            modifier = Modifier.size(if (isCompact) 40.dp else 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = "原网页",
                                tint = c.textPrimary,
                                modifier = Modifier.size(if (isCompact) 19.dp else 20.dp)
                            )
                        }
                    }

                    if (state.filters.size > 1) {
                        TopicFiltersRow(
                            filters = state.filters,
                            activeBaseUrl = state.currentBaseUrl,
                            horizontalPadding = pad,
                            onSelect = viewModel::selectFilter
                        )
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
                            val hasLogin = MoeApp.instance.session.hasLoginCookie()
                            Box(
                                modifier = Modifier.fillMaxSize().padding(pad),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                NoticeCard(
                                    message = if (state.challengeUrl != null) "请完成安全验证以继续浏览" else state.noticeMessage.orEmpty(),
                                    primaryButtonLabel = when {
                                        state.challengeUrl != null -> "安全验证"
                                        hasLogin -> "原网页查看"
                                        else -> "登录萌享"
                                    },
                                    onPrimaryClick = {
                                        if (state.challengeUrl != null || !hasLogin) onNeedLogin()
                                        else onOpenWebClick(state.currentBaseUrl, state.boardTitle)
                                    },
                                    onRetryClick = { viewModel.refresh() },
                                    modifier = Modifier.widthIn(max = 740.dp)
                                )
                            }
                        }
                        viewMode == ThreadViewMode.WATERFALL -> {
                            LazyVerticalStaggeredGrid(
                                state = staggeredState,
                                columns = StaggeredGridCells.Fixed(waterfallCols),
                                contentPadding = PaddingValues(pad),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalItemSpacing = gap,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (state.subBoards.isNotEmpty()) {
                                    item(span = StaggeredGridItemSpan.FullLine, key = "sub_boards") {
                                        SubBoardsStrip(
                                            subBoards = state.subBoards,
                                            columns = boardCols,
                                            iconSize = boardIconSize,
                                            compact = isDenseBoard,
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
                            LazyVerticalGrid(
                                state = gridListState,
                                columns = GridCells.Fixed(listCols),
                                contentPadding = PaddingValues(pad),
                                horizontalArrangement = Arrangement.spacedBy(gap),
                                verticalArrangement = Arrangement.spacedBy(gap),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                if (state.subBoards.isNotEmpty()) {
                                    item(span = { GridItemSpan(listCols) }, key = "sub_boards") {
                                        SubBoardsStrip(
                                            subBoards = state.subBoards,
                                            columns = boardCols,
                                            iconSize = boardIconSize,
                                            compact = isDenseBoard,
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
                        .padding(pad)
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
}

@Composable
private fun TopicFiltersRow(
    filters: List<TopicFilter>,
    activeBaseUrl: String,
    horizontalPadding: Dp,
    onSelect: (String) -> Unit
) {
    val c = MoeTheme.colors
    LazyRow(
        contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        rowItems(filters, key = { it.url }) { filter ->
            val selected = filter.url == activeBaseUrl ||
                (filter.selected && filters.none { it.url == activeBaseUrl })
            val bg by animateColorAsState(
                targetValue = if (selected) c.actionSoft else c.surfaceAlt,
                animationSpec = tween(200),
                label = "filter_bg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) c.action else c.textSecondary,
                animationSpec = tween(200),
                label = "filter_fg"
            )
            val interaction = remember { MutableInteractionSource() }
            Surface(
                onClick = { onSelect(filter.url) },
                interactionSource = interaction,
                color = bg,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (selected) c.action.copy(alpha = 0.35f) else c.border),
                modifier = Modifier.pressScale(interaction, 0.94f)
            ) {
                Text(
                    text = filter.label,
                    color = fg,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun SubBoardsStrip(
    subBoards: List<ForumBoard>,
    columns: Int,
    iconSize: Dp,
    compact: Boolean,
    spacing: Dp,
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
                        modifier = Modifier.weight(1f),
                        iconSize = iconSize,
                        compact = compact
                    )
                }
                repeat(columns - rowBoards.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
