package cc.moeshare.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.LocalLibrary
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.res.painterResource
import cc.moeshare.app.R
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cc.moeshare.app.data.ForumBoard
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.ui.components.NoticeCard
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale
import cc.moeshare.app.ui.theme.staggeredEntrance
import cc.moeshare.app.ui.viewmodel.BoardsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardsScreen(
    viewModel: BoardsViewModel,
    onBoardClick: (ForumBoard) -> Unit,
    onAnnouncementClick: (ThreadItem) -> Unit,
    onSessionPillClick: () -> Unit,
    onOpenWebClick: (url: String, title: String) -> Unit
) {
    val c = MoeTheme.colors
    val state by viewModel.uiState.collectAsState()
    val prefs = cc.moeshare.app.MoeApp.instance.container.prefs
    val settings by prefs.settings.collectAsState()
    var isEditing by remember { mutableStateOf(false) }

    val orderedBoards = remember(state.categories, settings.boardOrder) {
        val all = state.categories.flatMap { it.boards }.distinctBy { it.fid }
        if (settings.boardOrder.isEmpty()) {
            all
        } else {
            val byId = all.associateBy { it.fid }
            val ordered = settings.boardOrder.mapNotNull { byId[it] }
            val remaining = all.filterNot { it.fid in settings.boardOrder }
            ordered + remaining
        }
    }
    val visibleBoards = remember(orderedBoards, settings.hiddenBoardIds, isEditing) {
        if (isEditing) orderedBoards else orderedBoards.filterNot { it.fid in settings.hiddenBoardIds }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)
        val columns = widthClass.boardGridColumns(maxWidth)
        val iconSize = widthClass.boardIconSize(columns, maxWidth)
        val isDenseCard = widthClass.isCompact || (columns >= 3 && maxWidth < 410.dp)

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.header)
                    .statusBarsPadding()
                    .padding(start = widthClass.pagePadding, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MoeShare",
                    color = c.action,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Serif)
                )
                Box(Modifier.padding(start = 3.dp, top = 13.dp).size(5.dp).background(c.accent, RoundedCornerShape(1.dp)))
                Spacer(Modifier.weight(1f))
                val editInteraction = remember { MutableInteractionSource() }
                TextButton(
                    onClick = { isEditing = !isEditing },
                    interactionSource = editInteraction,
                    modifier = Modifier.pressScale(editInteraction, 0.94f)
                ) {
                    if (!isEditing) {
                        Icon(Icons.Rounded.Edit, null, Modifier.size(16.dp), tint = c.action)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    AnimatedContent(
                        targetState = isEditing,
                        transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                        label = "edit_mode_label"
                    ) { editing ->
                        Text(
                            text = if (editing) "完成" else "编辑",
                            color = c.action,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
            HorizontalDivider(color = c.border)
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.weight(1f)
            ) {
                val gridState = rememberLazyGridState()
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier
                            .widthIn(max = 1200.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(widthClass.pagePadding),
                        horizontalArrangement = Arrangement.spacedBy(widthClass.itemSpacing),
                        verticalArrangement = Arrangement.spacedBy(widthClass.itemSpacing)
                    ) {
                        // Challenge / Error Banner if triggered
                        if (state.challengeUrl != null || state.errorMessage != null) {
                            item(key = "notice", span = { GridItemSpan(maxLineSpan) }) {
                                NoticeCard(
                                    message = if (state.challengeUrl != null) "请完成安全验证以继续浏览" else state.errorMessage.orEmpty(),
                                    primaryButtonLabel = if (state.challengeUrl != null) "安全验证" else "原网页查看",
                                    onPrimaryClick = {
                                        if (state.challengeUrl != null) onSessionPillClick()
                                        else onOpenWebClick("https://moeshare.cc/", "萌享")
                                    },
                                    onRetryClick = { viewModel.refresh() }
                                )
                            }
                        }

                        // Guest Welcome CTA Banner
                        if (!state.isLoggedIn && state.challengeUrl == null) {
                            item(key = "guest_cta", span = { GridItemSpan(maxLineSpan) }) {
                                Surface(
                                    color = c.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, c.border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LockOpen,
                                            contentDescription = null,
                                            tint = c.action,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "访客模式",
                                                color = c.textPrimary,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                            Text(
                                                text = "登录或完成安全验证后可浏览全部漫画版块",
                                                color = c.textSecondary,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                        val loginInteraction = remember { MutableInteractionSource() }
                                        Button(
                                            onClick = onSessionPillClick,
                                            interactionSource = loginInteraction,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = c.action,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.pressScale(loginInteraction, 0.94f)
                                        ) {
                                            Text("登录", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }

                        if (!isEditing && state.announcements.isNotEmpty()) {
                            item(key = "announcements", span = { GridItemSpan(maxLineSpan) }) {
                                AnnouncementBanner(state.announcements, onAnnouncementClick)
                            }
                        }
                        item(key = "directory", span = { GridItemSpan(maxLineSpan) }) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (isEditing) "管理版块" else "版块目录",
                                    color = c.textPrimary,
                                    style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.weight(1f)
                                )
                                if (orderedBoards.isNotEmpty()) {
                                    Text("${visibleBoards.size} 个版块", color = c.textMuted, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        if (isEditing || (orderedBoards.isNotEmpty() && visibleBoards.isEmpty())) {
                            item(key = "visibility_hint", span = { GridItemSpan(maxLineSpan) }) {
                                Text(
                                    text = if (isEditing) "点击版块可隐藏或重新显示" else "所有版块均已隐藏，点击「编辑」可重新显示。",
                                    color = c.textSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                )
                            }
                        }

                        itemsIndexed(
                            items = visibleBoards,
                            key = { _, board -> board.fid }
                        ) { index, board ->
                            BoardCard(
                                board = board,
                                isGeneralCategory = board.fid in setOf("7", "9", "16"),
                                onClick = {
                                    if (isEditing) prefs.toggleBoardHidden(board.fid) else onBoardClick(board)
                                },
                                modifier = Modifier.staggeredEntrance(board.fid, index, slideOffsetPx = 22f),
                                isEditing = isEditing,
                                isHidden = board.fid in settings.hiddenBoardIds,
                                iconSize = iconSize,
                                compact = isDenseCard
                            )
                        }

                        item(key = "bottom_pad", span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementBanner(
    announcements: List<ThreadItem>,
    onClick: (ThreadItem) -> Unit
) {
    val c = MoeTheme.colors
    var activeIndex by remember(announcements) { mutableIntStateOf(0) }
    val safeIndex = activeIndex.coerceIn(0, announcements.lastIndex)
    val active = announcements[safeIndex]
    val bannerInteraction = remember { MutableInteractionSource() }

    Surface(
        onClick = { onClick(active) },
        interactionSource = bannerInteraction,
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(bannerInteraction, 0.985f),
        color = c.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Campaign,
                contentDescription = null,
                tint = c.action,
                modifier = Modifier.size(18.dp)
            )
            AnimatedContent(
                targetState = active,
                transitionSpec = {
                    (fadeIn(tween(200)) + slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it / 2 }) togetherWith
                        (fadeOut(tween(150)) + slideOutVertically(tween(180)) { -it / 2 })
                },
                label = "announcement_slide",
                modifier = Modifier.weight(1f)
            ) { item ->
                Text(
                    text = item.title,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (announcements.size > 1) {
                val switchInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = { activeIndex = (safeIndex + 1) % announcements.size },
                    interactionSource = switchInteraction,
                    color = c.actionSoft,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.pressScale(switchInteraction, 0.93f)
                ) {
                    Text(
                        text = "${safeIndex + 1}/${announcements.size} 切换",
                        color = c.action,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = c.action,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun BoardCard(
    board: ForumBoard,
    isGeneralCategory: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isEditing: Boolean = false,
    isHidden: Boolean = false,
    iconSize: Dp = 60.dp,
    compact: Boolean = false
) {
    val c = MoeTheme.colors
    val iconRes = remember(board.name) { boardIconRes(board.name) }
    val interaction = remember { MutableInteractionSource() }
    val cardBg by animateColorAsState(
        targetValue = if (isHidden) c.surfaceAlt else c.surface,
        animationSpec = tween(200),
        label = "board_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isEditing && !isHidden) c.action.copy(alpha = 0.45f) else c.border,
        animationSpec = tween(200),
        label = "board_border"
    )
    val iconAlpha by animateFloatAsState(
        targetValue = if (isHidden) 0.42f else 1f,
        animationSpec = tween(200),
        label = "board_icon_alpha"
    )

    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier
            .fillMaxWidth()
            .pressScale(interaction),
        color = cardBg,
        shape = RoundedCornerShape(12.dp),
        shadowElevation = if (isHidden) 0.dp else 1.dp,
        border = BorderStroke(0.8.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = if (compact) 4.dp else 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(Modifier.height(18.dp))
                when {
                    isEditing -> Icon(
                        imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (isHidden) "已隐藏，点击显示" else "已显示，点击隐藏",
                        tint = if (isHidden) c.textSecondary else c.action,
                        modifier = Modifier.size(18.dp)
                    )
                    board.requiresLogin -> Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "需要登录",
                        tint = c.textMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    board.todayCount.isNotEmpty() && board.todayCount != "0" -> {
                        Box(Modifier.size(5.dp).background(c.accent, RoundedCornerShape(50)))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "+${board.todayCount}",
                            color = c.textSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .alpha(iconAlpha)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (iconRes != null) Color.White else c.actionSoft),
                contentAlignment = Alignment.Center
            ) {
                if (iconRes != null) {
                    Image(
                        painter = painterResource(id = iconRes),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = boardFallbackIcon(board.name, isGeneralCategory),
                        contentDescription = null,
                        tint = c.action,
                        modifier = Modifier.size(if (compact) 24.dp else 28.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(if (compact) 8.dp else 10.dp))
            Text(
                text = board.name,
                color = if (isHidden) c.textSecondary else c.textPrimary,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

private fun boardIconRes(name: String): Int? {
    // 去掉空白与各种中圆点（「里·万事屋」的点在不同页面可能是 ·/•/・），保证同一板块命中同一图标
    val n = name.filterNot { it.isWhitespace() }
        .uppercase()
        .replace("·", "")
        .replace("•", "")
        .replace("・", "")
        .replace("．", "")
    val exact = when (n) {
        "自制漫画分享区" -> R.drawable.ic_board_34
        "原创自由分享区" -> R.drawable.ic_board_35
        "实体首发补档区", "首发补档区" -> R.drawable.ic_board_4
        "实体二次分流区", "二次分流区" -> R.drawable.ic_board_42
        "繁体中文电子版", "繁中电子版", "繁體中文電子版" -> R.drawable.ic_board_22
        "简体中文电子版", "简中电子版", "簡體中文電子版" -> R.drawable.ic_board_33
        "原版漫画分享区", "外文原版分享区" -> R.drawable.ic_board_46
        "汉化连载发布区" -> R.drawable.ic_board_5
        "漫画研讨区", "漫画综合讨论区" -> R.drawable.ic_board_6
        "坛娘相谈室" -> R.drawable.ic_board_9
        "自由交流区", "萌享会员自由交流区" -> R.drawable.ic_board_16
        "万事屋" -> R.drawable.ic_board_7
        "原创内部分享区" -> R.drawable.ic_board_original_internal
        "实体自由分流区", "实体自由分享区" -> R.drawable.ic_board_physical_free
        "电子内部分享区" -> R.drawable.ic_board_digital_internal
        "非单行本分享区" -> R.drawable.ic_board_non_tankobon
        "漫画职人交流区", "扫漫职人交流区" -> R.drawable.ic_board_artisan
        "研讨区活动专区", "漫画研讨区活动专区", "研讨活动专区" -> R.drawable.ic_board_event
        "连载单话网盘载点区" -> R.drawable.ic_board_serial_disk
        "ACG文章转载评论区" -> R.drawable.ic_board_acg_comment
        "后花园" -> R.drawable.ic_board_garden
        "避风港", "连载区避风港" -> R.drawable.ic_board_haven
        "回收站", "死档回收站" -> R.drawable.ic_board_recycle
        "实体死档回收站" -> R.drawable.ic_board_recycle_physical
        "电子死档回收站" -> R.drawable.ic_board_recycle_digital
        "外文区死档回收站", "外文死档回收站" -> R.drawable.ic_board_recycle_foreign
        "单话连载汉化合集区", "单话汉化合集区" -> R.drawable.ic_board_hanhua_collection
        "里万事屋", "裡萬事屋" -> R.drawable.ic_board_mansion_inner
        "外文综合分享区" -> R.drawable.ic_board_foreign
        else -> null
    }
    if (exact != null) return exact
    // 关键词兜底：线上板块名可能多带「区 / 板块」后缀或省掉前缀
    return when {
        n.contains("回收站") -> when {
            n.contains("实体") -> R.drawable.ic_board_recycle_physical
            n.contains("电子") -> R.drawable.ic_board_recycle_digital
            n.contains("外文") || n.contains("外语") -> R.drawable.ic_board_recycle_foreign
            else -> R.drawable.ic_board_recycle
        }
        n.contains("汉化合集") || n.contains("单话连载") -> R.drawable.ic_board_hanhua_collection
        n.contains("避风港") -> R.drawable.ic_board_haven
        n.contains("万事屋") ->
            if (n.contains("里")) R.drawable.ic_board_mansion_inner else R.drawable.ic_board_7
        else -> null
    }
}

private fun boardFallbackIcon(name: String, isGeneralCategory: Boolean): ImageVector = when {
    name.contains("原创") -> Icons.Rounded.AutoStories
    name.contains("汉化") || name.contains("翻译") -> Icons.Rounded.Translate
    name.contains("生肉") || name.contains("日文") || name.contains("原版") -> Icons.AutoMirrored.Rounded.MenuBook
    name.contains("画集") || name.contains("插画") || name.contains("同人") -> Icons.Rounded.Brush
    name.contains("图包") || name.contains("写真") || name.contains("CG") -> Icons.Rounded.PhotoLibrary
    name.contains("小说") || name.contains("文学") -> Icons.Rounded.LocalLibrary
    name.contains("动画") || name.contains("番剧") || name.contains("视频") -> Icons.Rounded.Movie
    name.contains("音乐") || name.contains("OST") || name.contains("音频") -> Icons.Rounded.MusicNote
    name.contains("游戏") || name.contains("Gal") -> Icons.Rounded.SportsEsports
    name.contains("资源") || name.contains("合集") || name.contains("求物") -> Icons.Rounded.FolderZip
    name.contains("相谈") || name.contains("公告") || name.contains("事务") -> Icons.Rounded.Campaign
    name.contains("求助") || name.contains("问答") -> Icons.Rounded.QuestionAnswer
    name.contains("水") || name.contains("闲聊") || name.contains("交流") -> Icons.Rounded.Forum
    name.contains("精选") || name.contains("推荐") -> Icons.Rounded.Star
    isGeneralCategory -> Icons.Rounded.Public
    else -> Icons.Rounded.Favorite
}
