package cc.moeshare.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.components.BottomPagerBar
import cc.moeshare.app.ui.components.NoticeCard
import cc.moeshare.app.ui.components.ScrollToTopPill
import cc.moeshare.app.ui.components.PinnedThreadsBanner
import cc.moeshare.app.ui.components.ThreadListCard
import cc.moeshare.app.ui.components.ThreadListSkeleton
import cc.moeshare.app.ui.components.ThreadWaterfallCard
import cc.moeshare.app.ui.components.ViewModeToggleChip
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    viewMode: ThreadViewMode,
    onToggleViewMode: () -> Unit,
    onThreadClick: (ThreadItem) -> Unit,
    onOpenWebClick: (url: String, title: String) -> Unit
) {
    val c = MoeTheme.colors
    val state by viewModel.uiState.collectAsState()
    val keyboard = LocalSoftwareKeyboardController.current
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

    LaunchedEffect(state.currentPage, state.items.firstOrNull()?.tid) {
        if (state.items.isNotEmpty()) {
            listState.scrollToItem(0)
            gridState.scrollToItem(0)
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
            Column(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                text = "输入漫画名、作者或关键词...",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = c.orange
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
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.orange,
                            unfocusedBorderColor = c.border,
                            focusedContainerColor = c.surfaceAlt,
                            unfocusedContainerColor = c.surfaceAlt
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { triggerSearch() }),
                        modifier = Modifier.weight(1f)
                    )

                    Button(
                        onClick = { triggerSearch() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.orange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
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
                        FilterChip(
                            selected = selected,
                            onClick = { viewModel.setSearchType(typeKey) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = c.orangeSoft,
                                selectedLabelColor = c.orange,
                                containerColor = c.surfaceAlt,
                                labelColor = c.textSecondary
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = c.border,
                                selectedBorderColor = c.orange.copy(alpha = 0.35f)
                            )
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

        if (state.isLoading) {
            LinearProgressIndicator(
                color = c.orange,
                trackColor = c.orangeSoft,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            HorizontalDivider(color = c.border)
        }

        Box(modifier = Modifier.weight(1f)) {
            when {
                state.isLoading && state.items.isEmpty() -> {
                    ThreadListSkeleton()
                }
                !state.hasSearched || (state.items.isEmpty() && state.noticeMessage == null) -> {
                    LazyColumn(
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (state.history.isNotEmpty()) {
                            item {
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
                                                Surface(
                                                    color = c.surfaceAlt,
                                                    shape = RoundedCornerShape(999.dp),
                                                    border = BorderStroke(1.dp, c.border),
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .clickable { triggerSearch(kw) }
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

                        item {
                            Surface(
                                color = c.surface,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, c.border),
                                modifier = Modifier.fillMaxWidth()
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
                state.items.isEmpty() && state.noticeMessage != null -> {
                    Box(modifier = Modifier.padding(14.dp)) {
                        NoticeCard(
                            message = state.noticeMessage ?: "",
                            primaryButtonLabel = if (state.challengeUrl != null) "前往验证" else "打开原站搜索",
                            onPrimaryClick = {
                                onOpenWebClick(
                                    state.challengeUrl ?: "https://moeshare.cc/searcher.php",
                                    "萌享搜索"
                                )
                            },
                            onRetryClick = { triggerSearch() }
                        )
                    }
                }
                viewMode == ThreadViewMode.WATERFALL -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val cols = when {
                            maxWidth >= 960.dp -> 4
                            maxWidth >= 600.dp -> 3
                            else -> 2
                        }
                        val pinnedItems = remember(state.items) { state.items.filter { it.isAnnouncement || it.isSticky } }
                        val regularItems = remember(state.items) { state.items.filterNot { it.isAnnouncement || it.isSticky } }
                        LazyVerticalStaggeredGrid(
                            state = gridState,
                            columns = StaggeredGridCells.Fixed(cols),
                            contentPadding = PaddingValues(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalItemSpacing = 8.dp,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (pinnedItems.isNotEmpty()) {
                                item(key = "pinned_banner", span = StaggeredGridItemSpan.FullLine) {
                                    PinnedThreadsBanner(
                                        pinnedItems = pinnedItems,
                                        onItemClick = onThreadClick
                                    )
                                }
                            }
                            items(regularItems, key = { it.tid }) { item ->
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
                    val pinnedItems = remember(state.items) { state.items.filter { it.isAnnouncement || it.isSticky } }
                    val regularItems = remember(state.items) { state.items.filterNot { it.isAnnouncement || it.isSticky } }
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (pinnedItems.isNotEmpty()) {
                            item(key = "pinned_banner") {
                                PinnedThreadsBanner(
                                    pinnedItems = pinnedItems,
                                    onItemClick = onThreadClick
                                )
                            }
                        }
                        items(regularItems, key = { it.tid }) { item ->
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

            ScrollToTopPill(
                visible = showScrollTop && state.items.isNotEmpty(),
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
