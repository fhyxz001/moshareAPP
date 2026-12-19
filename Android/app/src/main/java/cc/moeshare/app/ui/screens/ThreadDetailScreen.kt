package cc.moeshare.app.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import cc.moeshare.app.MoeApp
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.data.ResourceLink
import cc.moeshare.app.ui.components.BottomPagerBar
import cc.moeshare.app.ui.components.NoticeCard
import cc.moeshare.app.ui.components.PostFloorCard
import cc.moeshare.app.ui.components.ScrollToTopPill
import cc.moeshare.app.ui.components.ShimmerBox
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale
import cc.moeshare.app.ui.theme.staggeredEntrance
import cc.moeshare.app.ui.viewmodel.ThreadDetailViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    viewModel: ThreadDetailViewModel,
    onBackClick: () -> Unit,
    onOpenThread: (tid: String, title: String) -> Unit,
    onOpenBoard: (fid: String, title: String) -> Unit,
    onOpenImages: (images: List<String>, startIndex: Int) -> Unit,
    onOpenWebClick: (url: String, title: String) -> Unit,
    onNeedLogin: () -> Unit
) {
    val c = MoeTheme.colors
    val ctx = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState(viewModel.viewport.index, viewModel.viewport.offset)
    val scope = rememberCoroutineScope()
    val showScrollTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
    }
    val showTitleInBar by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }

    var showReplySheet by remember { mutableStateOf(false) }
    var replyQuotePrefix by remember { mutableStateOf("") }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrEmpty()) {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    var displayedPage by rememberSaveable(state.tid) { mutableStateOf(viewModel.viewport.page) }
    DisposableEffect(viewModel, listState) {
        onDispose {
            viewModel.rememberViewport(displayedPage, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    LaunchedEffect(state.currentPage, state.posts, state.pendingJump, state.onlyOp, state.isRefreshing) {
        if (state.posts.isEmpty() || state.isRefreshing) return@LaunchedEffect
        val page = state.currentPage
        val posts = state.posts
        val jump = state.pendingJump
        if (jump != null) {
            val index = jump.resolveIndex(posts)
            // Item zero is the thread header, not a floor.
            listState.scrollToItem(index?.plus(1) ?: 0)
            displayedPage = page
            viewModel.finishJump(jump, index != null && posts[index].pid == jump.pid)
            return@LaunchedEffect
        }
        if (displayedPage != page) {
            listState.scrollToItem(0)
            displayedPage = page
        }
        // Use the rendered PID, not an index into the unfiltered list. Never
        // replace a saved position just because page one was opened again.
        snapshotFlow {
            val first = listState.firstVisibleItemIndex
            when {
                listState.isScrollInProgress && lifecycleState.isAtLeast(Lifecycle.State.RESUMED) -> null
                !listState.canScrollForward && listState.canScrollBackward ->
                    listState.layoutInfo.visibleItemsInfo.lastOrNull { it.key != "bottom_space" }?.key
                first == 0 && page == 1 -> null
                else -> listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == first.coerceAtLeast(1) }?.key
            }
        }.collect { pid ->
            posts.firstOrNull { it.pid == pid && it.pid != "tpc" }?.let { viewModel.recordPosition(page, it) }
        }
    }

    // Purchase Confirmation Dialog
    state.confirmBuyDialog?.let { dlg ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBuyDialogs,
            title = { Text("确认购买解锁", style = MaterialTheme.typography.titleMedium) },
            text = { Text(dlg.message, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmPurchase,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text("确认购买")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        viewModel.dismissBuyDialogs()
                        onOpenWebClick(viewModel.currentThreadUrl(), "购买帖子")
                    }) {
                        Text("原网页购买")
                    }
                    TextButton(onClick = viewModel::dismissBuyDialogs) {
                        Text("取消")
                    }
                }
            }
        )
    }

    // Purchase Error Dialog
    state.errorBuyDialog?.let { errMsg ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBuyDialogs,
            title = { Text("购买提示", style = MaterialTheme.typography.titleMedium) },
            text = { Text(errMsg, style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissBuyDialogs()
                        viewModel.loadPage(state.currentPage, forceRefresh = true)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text("刷新帖子")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        viewModel.dismissBuyDialogs()
                        onOpenWebClick(viewModel.currentThreadUrl(), "购买帖子")
                    }) {
                        Text("原网页打开")
                    }
                    TextButton(onClick = viewModel::dismissBuyDialogs) {
                        Text("关闭")
                    }
                }
            }
        )
    }

    // Reply Composer Bottom Sheet
    if (showReplySheet) {
        ReplyBottomSheet(
            threadTitle = state.title,
            initialText = replyQuotePrefix,
            isSubmitting = state.isSubmittingReply,
            onDismiss = { showReplySheet = false },
            onSubmit = { text ->
                viewModel.submitReply(text) {
                    showReplySheet = false
                    replyQuotePrefix = ""
                }
            }
        )
    }

    fun openReplyFor(quotePost: PostFloor? = null) {
        if (!MoeApp.instance.session.hasLoginCookie()) {
            Toast.makeText(ctx, "请先登录后再回复", Toast.LENGTH_SHORT).show()
            onNeedLogin()
            return
        }
        replyQuotePrefix = if (quotePost != null) {
            val snippet = quotePost.plainText.replace(Regex("\\s+"), " ").take(90)
            "[quote]引用 ${quotePost.floorLabel} ${quotePost.author}: $snippet[/quote]\n"
        } else {
            ""
        }
        showReplySheet = true
    }

    val bookmarkScale = remember { Animatable(1f) }
    var previousBookmarkState by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(state.isBookmarked) {
        if (previousBookmarkState != null && previousBookmarkState != state.isBookmarked && state.isBookmarked) {
            bookmarkScale.snapTo(1.28f)
            bookmarkScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
        previousBookmarkState = state.isBookmarked
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)
        val isCompact = widthClass.isCompact
        val pagePadding = widthClass.pagePadding
        val itemSpacing = widthClass.itemSpacing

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

                        AnimatedContent(
                            targetState = showTitleInBar,
                            transitionSpec = {
                                (fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                                    slideInVertically(tween(200, easing = FastOutSlowInEasing)) { it / 3 }) togetherWith
                                    (fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 3 })
                            },
                            label = "detail_bar_title",
                            modifier = Modifier.weight(1f)
                        ) { showThreadTitle ->
                            Text(
                                text = if (showThreadTitle) state.title else "帖子详情",
                                color = c.textPrimary,
                                style = if (isCompact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 6.dp))

                        // OP-only Filter Pill
                        val opInteraction = remember { MutableInteractionSource() }
                        val opChipColor by animateColorAsState(
                            targetValue = if (state.onlyOp) c.actionSoft else c.header,
                            animationSpec = tween(220),
                            label = "op_chip_bg"
                        )
                        val opContentColor by animateColorAsState(
                            targetValue = if (state.onlyOp) c.action else c.textSecondary,
                            animationSpec = tween(220),
                            label = "op_chip_fg"
                        )
                        Surface(
                            onClick = viewModel::toggleOnlyOp,
                            interactionSource = opInteraction,
                            modifier = Modifier.pressScale(opInteraction, 0.94f),
                            color = opChipColor,
                            border = BorderStroke(
                                1.dp,
                                if (state.onlyOp) c.action.copy(alpha = 0.35f) else c.border
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = if (isCompact) 7.dp else 9.dp,
                                    vertical = 7.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonOutline,
                                    contentDescription = null,
                                    tint = opContentColor,
                                    modifier = Modifier.size(if (isCompact) 13.dp else 14.dp)
                                )
                                Text(
                                    text = "只看楼主",
                                    color = opContentColor,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        }

                        val bookmarkInteraction = remember { MutableInteractionSource() }
                        val bookmarkTint by animateColorAsState(
                            targetValue = if (state.isBookmarked) c.accent else c.textPrimary,
                            animationSpec = tween(220),
                            label = "bookmark_tint"
                        )
                        IconButton(
                            onClick = viewModel::toggleBookmark,
                            interactionSource = bookmarkInteraction,
                            modifier = Modifier
                                .size(if (isCompact) 40.dp else 48.dp)
                                .pressScale(bookmarkInteraction, 0.9f)
                        ) {
                            Icon(
                                imageVector = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = if (state.isBookmarked) "取消收藏" else "收藏",
                                tint = bookmarkTint,
                                modifier = Modifier.graphicsLayer {
                                    scaleX = bookmarkScale.value
                                    scaleY = bookmarkScale.value
                                }
                            )
                        }

                        IconButton(
                            onClick = { onOpenWebClick(viewModel.currentThreadUrl(), state.title) },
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
                    HorizontalDivider(color = c.border)
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                PullToRefreshBox(
                    isRefreshing = state.isRefreshing,
                    onRefresh = { viewModel.loadPage(state.currentPage, forceRefresh = true) },
                    modifier = Modifier
                        .widthIn(max = 740.dp)
                        .fillMaxSize()
                ) {
                    val visiblePosts = remember(state.posts, state.onlyOp, state.original) {
                        if (!state.onlyOp) state.posts else state.posts.filter { post ->
                            state.original?.matches(post) ?: (post.pid == "tpc" || post.floorLabel == "楼主")
                        }
                    }

                    when {
                        state.isLoading -> {
                            DetailSkeleton(pagePadding = pagePadding, itemSpacing = itemSpacing)
                        }
                        state.posts.isEmpty() && state.noticeMessage != null -> {
                            val hasLogin = MoeApp.instance.session.hasLoginCookie()
                            Box(modifier = Modifier.padding(pagePadding)) {
                                NoticeCard(
                                    message = if (state.challengeUrl != null) "请完成安全验证以继续阅读" else state.noticeMessage.orEmpty(),
                                    primaryButtonLabel = when {
                                        state.challengeUrl != null -> "安全验证"
                                        hasLogin -> "原网页打开"
                                        else -> "登录萌享"
                                    },
                                    onPrimaryClick = {
                                        if (state.challengeUrl != null || !hasLogin) onNeedLogin()
                                        else onOpenWebClick(viewModel.currentThreadUrl(), state.title)
                                    },
                                    onRetryClick = { viewModel.loadPage(state.currentPage, forceRefresh = true) }
                                )
                            }
                        }
                        else -> {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(pagePadding),
                                verticalArrangement = Arrangement.spacedBy(itemSpacing),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                item(key = "thread_header") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .staggeredEntrance(key = "header_${state.tid}_${state.currentPage}", index = 0)
                                            .padding(horizontal = 6.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = state.title,
                                            color = c.textPrimary,
                                            style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall
                                        )
                                        Text(
                                            text = "TID #${state.tid}   ·   第 ${state.currentPage} / ${state.totalPages} 页   ·   本页 ${visiblePosts.size} 层",
                                            color = c.textSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        state.lastRead?.let { position ->
                                            val jumpInteraction = remember { MutableInteractionSource() }
                                            Surface(
                                                onClick = {
                                                    if (!state.isRefreshing && state.pendingJump == null) {
                                                        viewModel.jumpToLastRead()
                                                    }
                                                },
                                                enabled = !state.isRefreshing && state.pendingJump == null,
                                                interactionSource = jumpInteraction,
                                                color = c.tealSoft,
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, c.teal.copy(alpha = 0.25f)),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .pressScale(jumpInteraction, 0.975f)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.History,
                                                        contentDescription = null,
                                                        tint = c.teal,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "继续阅读 · 第 ${position.page} 页 ${position.floorLabel}",
                                                        color = c.teal,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                        contentDescription = null,
                                                        tint = c.teal,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (visiblePosts.isEmpty() && state.onlyOp) {
                                    item(key = "only_op_empty") {
                                        Surface(
                                            color = c.surface,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, c.border),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(20.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text(
                                                    text = "本页暂未检测到楼主发言",
                                                    color = c.textSecondary,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                                TextButton(onClick = viewModel::toggleOnlyOp) {
                                                    Text("查看全部楼层", color = c.action)
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    itemsIndexed(visiblePosts, key = { _, post -> post.pid }) { idx, post ->
                                        PostFloorCard(
                                            post = post,
                                            isPurchasing = state.isPurchasing,
                                            onImageClick = onOpenImages,
                                            onBuyClick = { p -> viewModel.purchaseFloor(p, onNeedLogin) },
                                            onQuoteReplyClick = { p -> openReplyFor(p) },
                                            onLinkClick = { url ->
                                                val linkedTid = MoeParser.extractTid(url)
                                                val linkedFid = MoeParser.extractFid(url)
                                                when {
                                                    linkedTid != null -> onOpenThread(linkedTid, "帖子 #$linkedTid")
                                                    linkedFid != null -> onOpenBoard(linkedFid, "版块 #$linkedFid")
                                                    else -> onOpenWebClick(url, "萌享链接")
                                                }
                                            },
                                            onResourceOpenClick = { res: ResourceLink ->
                                                onOpenWebClick(res.url, res.label)
                                            },
                                            modifier = Modifier.staggeredEntrance(
                                                key = "${state.currentPage}_${post.pid}",
                                                index = idx + 1
                                            )
                                        )
                                    }
                                }

                                item(key = "bottom_space") {
                                    Spacer(modifier = Modifier.height(6.dp))
                                }
                            }
                        }
                    }
                }

                ScrollToTopPill(
                    visible = showScrollTop && state.posts.isNotEmpty(),
                    onClick = { scope.launch { listState.animateScrollToItem(0) } },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(pagePadding)
                )
            }

            BottomPagerBar(
                currentPage = state.currentPage,
                totalPages = state.totalPages,
                onPrevPage = { if (state.currentPage > 1) viewModel.loadPage(state.currentPage - 1) },
                onNextPage = { if (state.currentPage < state.totalPages) viewModel.loadPage(state.currentPage + 1) },
                onJumpPage = { p -> viewModel.loadPage(p) },
                trailingAction = {
                    val replyInteraction = remember { MutableInteractionSource() }
                    Button(
                        onClick = { openReplyFor(null) },
                        interactionSource = replyInteraction,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.action,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(
                            horizontal = if (isCompact) 10.dp else 14.dp,
                            vertical = if (isCompact) 6.dp else 8.dp
                        ),
                        modifier = Modifier.pressScale(replyInteraction, 0.94f)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            modifier = Modifier.size(if (isCompact) 15.dp else 16.dp)
                        )
                        Spacer(modifier = Modifier.width(if (isCompact) 3.dp else 5.dp))
                        Text(
                            text = "回复",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReplyBottomSheet(
    threadTitle: String,
    initialText: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    val c = MoeTheme.colors
    var text by remember(initialText) { mutableStateOf(initialText) }
    val submitting = androidx.compose.runtime.rememberUpdatedState(isSubmitting)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !submitting.value || it != androidx.compose.material3.SheetValue.Hidden }
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = c.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "快速回复",
                color = c.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Re: $threadTitle",
                color = c.textMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                readOnly = isSubmitting,
                placeholder = { Text("输入回复内容…") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                    Text("取消")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onSubmit(text) },
                    enabled = !isSubmitting && text.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = MaterialTheme.colorScheme.onPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = c.action,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("发送中...")
                    } else {
                        Text("发送回复")
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@Composable
private fun DetailSkeleton(
    pagePadding: Dp = 14.dp,
    itemSpacing: Dp = 12.dp
) {
    val c = MoeTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(pagePadding),
        verticalArrangement = Arrangement.spacedBy(itemSpacing)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ShimmerBox(modifier = Modifier.fillMaxWidth().height(24.dp))
            ShimmerBox(modifier = Modifier.fillMaxWidth(0.55f).height(16.dp))
        }
        repeat(2) {
            Surface(
                color = c.surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, c.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ShimmerBox(modifier = Modifier.size(40.dp), shape = RoundedCornerShape(999.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ShimmerBox(modifier = Modifier.size(width = 100.dp, height = 14.dp))
                            ShimmerBox(modifier = Modifier.size(width = 72.dp, height = 10.dp))
                        }
                    }
                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(15.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth().height(15.dp))
                    ShimmerBox(modifier = Modifier.fillMaxWidth(0.75f).height(15.dp))
                }
            }
        }
    }
}
