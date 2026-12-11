package cc.moeshare.app.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import cc.moeshare.app.AppContainer
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.screens.BoardsScreen
import cc.moeshare.app.ui.screens.DiscoverScreen
import cc.moeshare.app.ui.screens.ImageViewerScreen
import cc.moeshare.app.ui.screens.ProfileScreen
import cc.moeshare.app.ui.screens.SavedThreadsScreen
import cc.moeshare.app.ui.screens.SearchScreen
import cc.moeshare.app.ui.screens.ThreadDetailScreen
import cc.moeshare.app.ui.screens.ThreadListScreen
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.viewmodel.BoardsViewModel
import cc.moeshare.app.ui.viewmodel.DiscoverViewModel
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
            val isPush = targetState.route !is MoeRoute.Home
            if (isPush) {
                (fadeIn(tween(200)) + slideInHorizontally(tween(240)) { it / 8 }) togetherWith
                    fadeOut(tween(180))
            } else {
                fadeIn(tween(180)) togetherWith
                    (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 })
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
                        onSelectTab = navVm::selectTab,
                        onToggleViewMode = ::toggleViewMode,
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
    onSelectTab: (HomeTab) -> Unit,
    onToggleViewMode: () -> Unit,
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
    val discoverVm: DiscoverViewModel = viewModel(
        viewModelStoreOwner = homeOwner,
        factory = remember { DiscoverViewModel.Factory(container.repository, container.session, container.prefs) }
    )
    val searchVm: SearchViewModel = viewModel(
        viewModelStoreOwner = homeOwner,
        factory = remember { SearchViewModel.Factory(container.repository, container.prefs) }
    )
    val profileVm: ProfileViewModel = viewModel(
        viewModelStoreOwner = homeOwner,
        factory = remember { ProfileViewModel.Factory(container.repository, container.session, container.prefs) }
    )

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f)) {
            Crossfade(
                targetState = currentTab,
                animationSpec = tween(160),
                label = "home_tab"
            ) { tab ->
                when (tab) {
                    HomeTab.BOARDS -> BoardsScreen(
                        viewModel = boardsVm,
                        onBoardClick = onOpenBoard,
                        onAnnouncementClick = { ann -> onOpenThread(ann.tid, ann.title, "站内公告") },
                        onQuickSearchClick = { onSelectTab(HomeTab.SEARCH) },
                        onSessionPillClick = {
                            if (container.session.hasLoginCookie()) {
                                onSelectTab(HomeTab.PROFILE)
                            } else {
                                onOpenLogin()
                            }
                        },
                        onOpenWebClick = onOpenWeb
                    )

                    HomeTab.DISCOVER -> DiscoverScreen(
                        viewModel = discoverVm,
                        viewMode = viewMode,
                        onToggleViewMode = onToggleViewMode,
                        onThreadClick = { item ->
                            onOpenThread(item.tid, item.title, item.boardName)
                        },
                        onOpenWebClick = onOpenWeb
                    )

                    HomeTab.SEARCH -> SearchScreen(
                        viewModel = searchVm,
                        viewMode = viewMode,
                        onToggleViewMode = onToggleViewMode,
                        onThreadClick = { item ->
                            onOpenThread(item.tid, item.title, item.boardName)
                        },
                        onOpenWebClick = onOpenWeb
                    )

                    HomeTab.PROFILE -> ProfileScreen(
                        viewModel = profileVm,
                        onOpenWebLogin = onOpenLogin,
                        onOpenDailyCheckIn = {
                            onOpenWeb("https://moeshare.cc/u.php", "每日打卡 / 个人空间")
                        },
                        onOpenSavedThreads = onOpenSavedThreads
                    )
                }
            }
        }

        HorizontalDivider(color = c.border)

        NavigationBar(
            containerColor = c.header,
            tonalElevation = androidx.compose.ui.unit.Dp.Hairline
        ) {
            val navItems = listOf(
                Triple(HomeTab.BOARDS, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
                Triple(HomeTab.DISCOVER, Icons.Rounded.Bolt, Icons.Outlined.Bolt),
                Triple(HomeTab.SEARCH, Icons.Rounded.Search, Icons.Outlined.Search),
                Triple(HomeTab.PROFILE, Icons.Rounded.Person, Icons.Outlined.Person)
            )
            for ((tab, selectedIcon, unselectedIcon) in navItems) {
                val selected = currentTab == tab
                NavigationBarItem(
                    selected = selected,
                    onClick = { onSelectTab(tab) },
                    icon = {
                        Icon(
                            imageVector = if (selected) selectedIcon else unselectedIcon,
                            contentDescription = tab.label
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
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = c.orange,
                        selectedTextColor = c.orange,
                        indicatorColor = c.orangeSoft,
                        unselectedIconColor = c.textMuted,
                        unselectedTextColor = c.textMuted
                    )
                )
            }
        }
    }
}
