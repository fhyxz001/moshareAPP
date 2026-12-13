package cc.moeshare.app.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import cc.moeshare.app.AppContainer
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.components.MoeBrandMark
import cc.moeshare.app.ui.screens.BoardsScreen
import cc.moeshare.app.ui.screens.ImageViewerScreen
import cc.moeshare.app.ui.screens.ProfileScreen
import cc.moeshare.app.ui.screens.SavedThreadsScreen
import cc.moeshare.app.ui.screens.SearchScreen
import cc.moeshare.app.ui.screens.ThreadDetailScreen
import cc.moeshare.app.ui.screens.ThreadListScreen
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.viewmodel.BoardsViewModel
import cc.moeshare.app.ui.viewmodel.ProfileViewModel
import cc.moeshare.app.ui.viewmodel.SearchViewModel
import cc.moeshare.app.ui.viewmodel.ThreadDetailViewModel
import cc.moeshare.app.ui.viewmodel.ThreadListViewModel

@Composable
fun MoeAppShell(
    container: AppContainer,
    navVm: MoeNavViewModel,
    onOpenWeb: (url: String, title: String) -> Unit,
    onOpenLogin: () -> Unit
) {
    val ctx = LocalContext.current
    val settings by container.prefs.settings.collectAsState()
    val backStack = navVm.backStack
    val currentEntry = backStack.last()
    val currentTab by navVm.currentTab

    BackHandler(enabled = backStack.size > 1 || currentTab != HomeTab.BOARDS) {
        navVm.pop()
    }

    fun toggleViewMode() {
        val next = if (settings.viewMode == ThreadViewMode.WATERFALL) {
            ThreadViewMode.LIST
        } else {
            ThreadViewMode.WATERFALL
        }
        container.prefs.setViewMode(next)
    }

    AnimatedContent(
        targetState = currentEntry,
        transitionSpec = {
            val isPush = !navVm.isPopTransition
            val isImageViewer = targetState.route is MoeRoute.ImageViewer || initialState.route is MoeRoute.ImageViewer
            when {
                isImageViewer -> {
                    (fadeIn(tween(220)) + scaleIn(tween(240), initialScale = 0.94f)) togetherWith
                        fadeOut(tween(180))
                }
                isPush -> {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 5 }) togetherWith
                        (fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.97f))
                }
                else -> {
                    (fadeIn(tween(200)) + scaleIn(tween(220), initialScale = 0.97f)) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(240)) { it / 5 })
                }
            }
        },
        contentKey = { it.id },
        label = "root_nav"
    ) { entry ->
        CompositionLocalProvider(LocalViewModelStoreOwner provides entry) {
            when (val route = entry.route) {
                is MoeRoute.Home -> {
                    HomeTabsContainer(
                        container = container,
                        homeOwner = entry,
                        currentTab = currentTab,
                        viewMode = settings.viewMode,
                        onToggleViewMode = ::toggleViewMode,
                        onSelectTab = navVm::selectTab,
                        onOpenBoard = { board ->
                            if (board.requiresLogin && !container.session.hasLoginCookie()) {
                                Toast.makeText(ctx, "该漫画版块需登录后浏览", Toast.LENGTH_SHORT).show()
                                onOpenLogin()
                            } else {
                                navVm.push(MoeRoute.ThreadList(board.fid, board.name))
                            }
                        },
                        onOpenThread = { tid, title, boardName ->
                            navVm.push(MoeRoute.ThreadDetail(tid, title, boardName))
                        },
                        onOpenSavedThreads = { initialTab ->
                            navVm.push(MoeRoute.SavedThreads(initialTab))
                        },
                        onOpenWeb = onOpenWeb,
                        onOpenLogin = onOpenLogin
                    )
                }

                is MoeRoute.ThreadList -> {
                    val vm: ThreadListViewModel = viewModel(
                        key = "tl_${entry.id}",
                        factory = remember(route.fid, route.title) {
                            ThreadListViewModel.Factory(
                                fid = route.fid,
                                initialTitle = route.title,
                                repository = container.repository,
                                session = container.session,
                                prefs = container.prefs
                            )
                        }
                    )
                    ThreadListScreen(
                        viewModel = vm,
                        onNeedLogin = onOpenLogin,
                        viewMode = settings.viewMode,
                        onToggleViewMode = ::toggleViewMode,
                        onBackClick = { navVm.pop() },
                        onSubBoardClick = { sub ->
                            navVm.push(MoeRoute.ThreadList(sub.fid, sub.name))
                        },
                        onThreadClick = { item ->
                            navVm.push(MoeRoute.ThreadDetail(item.tid, item.title, route.title))
                        },
                        onOpenWebClick = onOpenWeb
                    )
                }

                is MoeRoute.ThreadDetail -> {
                    val vm: ThreadDetailViewModel = viewModel(
                        key = "td_${entry.id}",
                        factory = remember(route.tid, route.title, route.boardName) {
                            ThreadDetailViewModel.Factory(
                                tid = route.tid,
                                initialTitle = route.title,
                                boardNameHint = route.boardName,
                                repository = container.repository,
                                session = container.session,
                                prefs = container.prefs
                            )
                        }
                    )
                    ThreadDetailScreen(
                        viewModel = vm,
                        onBackClick = { navVm.pop() },
                        onOpenThread = { tid, title ->
                            navVm.push(MoeRoute.ThreadDetail(tid, title))
                        },
                        onOpenBoard = { fid, title ->
                            navVm.push(MoeRoute.ThreadList(fid, title))
                        },
                        onOpenImages = { images, idx ->
                            navVm.push(MoeRoute.ImageViewer(images, idx))
                        },
                        onOpenWebClick = onOpenWeb,
                        onNeedLogin = onOpenLogin
                    )
                }

                is MoeRoute.SavedThreads -> {
                    SavedThreadsScreen(
                        prefs = container.prefs,
                        initialTab = route.initialTab,
                        onBackClick = { navVm.pop() },
                        onThreadClick = { tid, title ->
                            navVm.push(MoeRoute.ThreadDetail(tid, title))
                        }
                    )
                }

                is MoeRoute.ImageViewer -> {
                    ImageViewerScreen(
                        images = route.images,
                        initialIndex = route.startIndex,
                        onClose = { navVm.pop() }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeTabsContainer(
    container: AppContainer,
    homeOwner: NavStackEntry,
    currentTab: HomeTab,
    viewMode: ThreadViewMode,
    onToggleViewMode: () -> Unit,
    onSelectTab: (HomeTab) -> Unit,
    onOpenBoard: (cc.moeshare.app.data.ForumBoard) -> Unit,
    onOpenThread: (tid: String, title: String, boardName: String) -> Unit,
    onOpenSavedThreads: (initialTab: Int) -> Unit,
    onOpenWeb: (url: String, title: String) -> Unit,
    onOpenLogin: () -> Unit
) {
    val c = MoeTheme.colors

    val boardsVm: BoardsViewModel = viewModel(
        viewModelStoreOwner = homeOwner,
        factory = remember { BoardsViewModel.Factory(container.repository, container.session) }
    )
    val profileVm: ProfileViewModel = viewModel(
        viewModelStoreOwner = homeOwner,
        factory = remember { ProfileViewModel.Factory(container.repository, container.session, container.prefs) }
    )

    val navItems = remember {
        listOf(
            Triple(HomeTab.BOARDS, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
            Triple(HomeTab.SEARCH, Icons.Rounded.Search, Icons.Outlined.Search),
            Triple(HomeTab.PROFILE, Icons.Rounded.Person, Icons.Outlined.Person)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)

        @Composable
        fun TabContent(modifier: Modifier = Modifier) {
            Box(modifier = modifier) {
                Crossfade(
                    targetState = currentTab,
                    animationSpec = tween(200),
                    label = "home_tab"
                ) { tab ->
                    when (tab) {
                        HomeTab.BOARDS -> BoardsScreen(
                            viewModel = boardsVm,
                            onBoardClick = onOpenBoard,
                            onAnnouncementClick = { ann -> onOpenThread(ann.tid, ann.title, "站内公告") },
                            onSessionPillClick = onOpenLogin,
                            onOpenWebClick = onOpenWeb
                        )

                        HomeTab.SEARCH -> SearchScreen(
                            viewModel = viewModel(
                                viewModelStoreOwner = homeOwner,
                                factory = remember { SearchViewModel.Factory(container.repository, container.prefs) }
                            ),
                            viewMode = viewMode,
                            onToggleViewMode = onToggleViewMode,
                            onThreadClick = { onOpenThread(it.tid, it.title, it.boardName) },
                            onOpenWebClick = onOpenWeb,
                            onLogin = onOpenLogin
                        )

                        HomeTab.PROFILE -> ProfileScreen(
                            viewModel = profileVm,
                            onLogin = onOpenLogin,
                            onOpenDailyCheckIn = {
                                onOpenWeb("https://moeshare.cc/u.php", "每日打卡 / 个人空间")
                            },
                            onOpenSavedThreads = onOpenSavedThreads
                        )
                    }
                }
            }
        }

        if (widthClass.useNavigationRail) {
            // Adaptive Tablet / Foldable / Landscape NavigationRail layout
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = c.header,
                    header = {
                        Column(modifier = Modifier.statusBarsPadding()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            MoeBrandMark(size = 34.dp)
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    },
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(modifier = Modifier.weight(0.25f))
                    for ((tab, selectedIcon, unselectedIcon) in navItems) {
                        val selected = currentTab == tab
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.04f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                            label = "rail_icon_scale"
                        )
                        NavigationRailItem(
                            selected = selected,
                            onClick = { onSelectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) selectedIcon else unselectedIcon,
                                    contentDescription = null,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                )
                            },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = c.action,
                                selectedTextColor = c.action,
                                indicatorColor = c.accent.copy(alpha = 0.16f),
                                unselectedIconColor = c.textMuted,
                                unselectedTextColor = c.textMuted
                            )
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }

                VerticalDivider(color = c.border)

                TabContent(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(c.bg)
                )
            }
        } else {
            // Standard Phone Bottom NavigationBar layout
            Column(modifier = Modifier.fillMaxSize()) {
                TabContent(modifier = Modifier.weight(1f))

                HorizontalDivider(color = c.border)

                NavigationBar(
                    containerColor = c.header,
                    tonalElevation = Dp.Hairline
                ) {
                    for ((tab, selectedIcon, unselectedIcon) in navItems) {
                        val selected = currentTab == tab
                        val iconScale by animateFloatAsState(
                            targetValue = if (selected) 1.04f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy),
                            label = "nav_icon_scale"
                        )
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onSelectTab(tab) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) selectedIcon else unselectedIcon,
                                    contentDescription = tab.label,
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = c.action,
                                indicatorColor = c.accent.copy(alpha = 0.16f),
                                unselectedIconColor = c.textMuted
                            )
                        )
                    }
                }
            }
        }
    }
}
