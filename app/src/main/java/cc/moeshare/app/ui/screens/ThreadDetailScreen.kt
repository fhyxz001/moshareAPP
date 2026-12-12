package cc.moeshare.app.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showScrollTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 1 }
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

    LaunchedEffect(state.currentPage, state.posts.firstOrNull()?.pid) {
        if (state.posts.isNotEmpty()) {
            listState.scrollToItem(0)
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
                    colors = ButtonDefaults.buttonColors(containerColor = c.orange, contentColor = Color.White)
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
                    colors = ButtonDefaults.buttonColors(containerColor = c.orange, contentColor = Color.White)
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
                        text = state.title,
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // OP-only Filter Pill
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = viewModel::toggleOnlyOp),
                        color = if (state.onlyOp) c.orangeSoft else c.surfaceAlt,
                        border = BorderStroke(
                            1.dp,
                            if (state.onlyOp) c.orange.copy(alpha = 0.35f) else c.border
                        ),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonOutline,
                                contentDescription = null,
                                tint = if (state.onlyOp) c.orange else c.textSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "楼主",
                                color = if (state.onlyOp) c.orange else c.textSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    IconButton(onClick = viewModel::toggleBookmark) {
                        Icon(
                            imageVector = if (state.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "收藏",
                            tint = if (state.isBookmarked) c.orange else c.textPrimary
                        )
                    }

                    IconButton(
                        onClick = { onOpenWebClick(viewModel.currentThreadUrl(), state.title) }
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

        Box(
            modifier = Modifier.weight(1f),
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
                        DetailSkeleton()
                    }
                    state.posts.isEmpty() && state.noticeMessage != null -> {
                        Box(modifier = Modifier.padding(14.dp)) {
                            NoticeCard(
                                message = state.noticeMessage ?: "",
                                primaryButtonLabel = if (state.challengeUrl != null) "前往验证" else "原网页打开 / 登录",
                                onPrimaryClick = {
                                    onOpenWebClick(
                                        state.challengeUrl ?: viewModel.currentThreadUrl(),
                                        state.title
                                    )
                                    viewModel.clearChallenge()
                                },
                                onRetryClick = { viewModel.loadPage(state.currentPage, forceRefresh = true) }
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            // Thread Title Banner Card
                            item(key = "thread_header") {
                                Surface(
                                    color = c.surface,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, c.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = state.title,
                                            color = c.textPrimary,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = "TID #${state.tid} · 第 ${state.currentPage} / ${state.totalPages} 页 · 本页 ${visiblePosts.size} 层",
                                            color = c.textMuted,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }

                            if (visiblePosts.isEmpty() && state.onlyOp) {
                                item(key = "only_op_empty") {
                                    Surface(
                                        color = c.surface,
                                        shape = RoundedCornerShape(16.dp),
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
                                                Text("查看全部楼层", color = c.orange)
                                            }
                                        }
                                    }
                                }
                            } else {
                                items(visiblePosts, key = { it.pid }) { post ->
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
                                        }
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
                    .padding(14.dp)
            )
        }

        BottomPagerBar(
            currentPage = state.currentPage,
            totalPages = state.totalPages,
            onPrevPage = { if (state.currentPage > 1) viewModel.loadPage(state.currentPage - 1) },
            onNextPage = { if (state.currentPage < state.totalPages) viewModel.loadPage(state.currentPage + 1) },
            onJumpPage = { p -> viewModel.loadPage(p) },
            trailingAction = {
                Button(
                    onClick = { openReplyFor(null) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.orange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("回复", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                }
            }
        )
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
                placeholder = { Text("输入回复内容，支持简洁讨论...") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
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
                    colors = ButtonDefaults.buttonColors(containerColor = c.orange, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = Color.White,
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
private fun DetailSkeleton() {
    val c = MoeTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = c.surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, c.border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(20.dp))
                ShimmerBox(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp))
            }
        }
        repeat(2) {
            Surface(
                color = c.surface,
                shape = RoundedCornerShape(16.dp),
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
