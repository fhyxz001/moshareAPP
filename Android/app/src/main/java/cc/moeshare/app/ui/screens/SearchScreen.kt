package cc.moeshare.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import cc.moeshare.app.ui.theme.pressScale
import cc.moeshare.app.ui.theme.staggeredEntrance
import cc.moeshare.app.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    viewMode: ThreadViewMode,
    onToggleViewMode: () -> Unit,
    onThreadClick: (ThreadItem) -> Unit,
    onLogin: () -> Unit,
    onOpenWebClick: (url: String, title: String) -> Unit
) {
    val c = MoeTheme.colors
    val state by viewModel.uiState.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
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

    LaunchedEffect(state.currentPage, state.items.firstOrNull()?.tid) {
        if (state.items.isNotEmpty()) {
            gridListState.scrollToItem(0)
            staggeredState.scrollToItem(0)
        }
    }

    fun triggerSearch(override: String? = null) {
        keyboard?.hide()
        viewModel.submitSearch(override)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        Surface(color = c.header) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val widthClass = ScreenWidthClass.fromWidth(maxWidth)
                Column(
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .padding(horizontal = widthClass.pagePadding, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "全站搜索",
                            color = c.textPrimary,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.items.isNotEmpty()) {
                            ViewModeToggleChip(viewMode = viewMode, onToggle = onToggleViewMode)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::updateQuery,
                            placeholder = {
                                Text(
                                    text = if (widthClass.isCompact) "关键词" else "漫画名、作者或关键词",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = c.action
                                )
                            },
                            trailingIcon = {
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateQuery("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "清除",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.action,
                                unfocusedBorderColor = c.border,
                                focusedContainerColor = c.surface,
                                unfocusedContainerColor = c.surfaceAlt
                            ),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                            modifier = Modifier.weight(1f)
                        )

                        val searchBtnInteraction = remember { MutableInteractionSource() }
                        Button(
                            onClick = { triggerSearch() },
                            interactionSource = searchBtnInteraction,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.action,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(
                                horizontal = if (widthClass.isCompact) 12.dp else 16.dp,
                                vertical = 14.dp
                            ),
                            modifier = Modifier.pressScale(searchBtnInteraction, 0.94f)
                        ) {
                            Text("搜索", fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("thread" to "搜主题", "user" to "搜作者").forEach { (typeKey, label) ->
                            val selected = state.searchType == typeKey
                            val chipInteraction = remember { MutableInteractionSource() }
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.setSearchType(typeKey) },
                                interactionSource = chipInteraction,
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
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
                                ),
                                modifier = Modifier.pressScale(chipInteraction, 0.95f)
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        if (state.hasSearched && !state.isLoading && state.items.isNotEmpty()) {
                            Text(
                                text = "本页 ${state.items.size} 条",
                                color = c.textMuted,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        if (state.isLoading) {
            LinearProgressIndicator(
                color = c.action,
                trackColor = c.actionSoft,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            HorizontalDivider(color = c.border)
        }

        Box(modifier = Modifier.weight(1f)) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val widthClass = ScreenWidthClass.fromWidth(maxWidth)
                val pad = widthClass.pagePadding
                val gap = widthClass.itemSpacing
                val (pinnedItems, regularItems) = remember(state.items) {
                    state.items.partition { it.isAnnouncement || it.isSticky }
                }

                when {
                    state.isLoading && state.items.isEmpty() -> {
                        if (viewMode == ThreadViewMode.WATERFALL) {
                            ThreadWaterfallSkeleton()
                        } else {
                            ThreadListSkeleton()
                        }
                    }
                    !state.hasSearched || (state.items.isEmpty() && state.noticeMessage == null) -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            LazyColumn(
                                contentPadding = PaddingValues(pad),
                                verticalArrangement = Arrangement.spacedBy(gap),
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxSize()
                            ) {
                                if (state.history.isNotEmpty()) {
                                    item(key = "history_card") {
                                        Surface(
                                            color = c.surface,
                                            shape = RoundedCornerShape(16.dp),
                                            border = BorderStroke(1.dp, c.border),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .staggeredEntrance("search_history_card", 0)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(14.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.History,
                                                        contentDescription = null,
                                                        tint = c.teal,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "最近搜索",
                                                        color = c.textPrimary,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    TextButton(
                                                        onClick = viewModel::clearHistory,
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = c.textMuted,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Spacer(modifier = Modifier.width(3.dp))
                                                        Text(
                                                            text = "清空",
                                                            color = c.textMuted,
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    }
                                                }
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    for (kw in state.history) {
                                                        val kwInteraction = remember { MutableInteractionSource() }
                                                        Surface(
                                                            onClick = { triggerSearch(kw) },
                                                            interactionSource = kwInteraction,
                                                            color = c.surfaceAlt,
                                                            shape = RoundedCornerShape(999.dp),
                                                            border = BorderStroke(1.dp, c.border),
                                                            modifier = Modifier.pressScale(kwInteraction, 0.94f)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier.padding(
                                                                    start = 12.dp,
                                                                    end = 8.dp,
                                                                    top = 6.dp,
                                                                    bottom = 6.dp
                                                                ),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                            ) {
                                                                Text(
                                                                    text = kw,
                                                                    color = c.textPrimary,
                                                                    style = MaterialTheme.typography.bodySmall
                                                                )
                                                                Icon(
                                                                    imageVector = Icons.Rounded.Close,
                                                                    contentDescription = "删除历史",
                                                                    tint = c.textMuted,
                                                                    modifier = Modifier
                                                                        .size(14.dp)
                                                                        .clickable { viewModel.removeHistory(kw) }
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item(key = "tips_card") {
                                    Surface(
                                        color = c.surface,
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, c.border),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .staggeredEntrance("search_tips_card", 1)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "搜索小贴士",
                                                color = c.textPrimary,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "• 原站许多繁体电子版或港台译名使用繁体字标题，简体未命中时建议尝试繁体关键词。\n• 全站搜索功能通常需要登录账号，未登录或触发验证时可前往网页版完成一次验证。",
                                                color = c.textSecondary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    state.items.isEmpty() && state.noticeMessage != null -> {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(pad),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            NoticeCard(
                                message = if (state.challengeUrl != null) "请完成安全验证后重试搜索" else state.noticeMessage.orEmpty(),
                                primaryButtonLabel = if (state.challengeUrl != null) "安全验证" else "打开原站搜索",
                                onPrimaryClick = {
                                    if (state.challengeUrl != null) onLogin()
                                    else onOpenWebClick("https://moeshare.cc/searcher.php", "萌享搜索")
                                },
                                onRetryClick = { triggerSearch() },
                                modifier = Modifier.widthIn(max = 760.dp)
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

        if (state.items.isNotEmpty() && state.totalPages > 1 && state.pageUrls.isNotEmpty()) {
            BottomPagerBar(
                currentPage = state.currentPage,
                totalPages = state.totalPages,
                onPrevPage = { viewModel.loadPage(state.currentPage - 1) },
                onNextPage = { viewModel.loadPage(state.currentPage + 1) },
                onJumpPage = { p -> viewModel.loadPage(p) }
            )
        }
    }
}
