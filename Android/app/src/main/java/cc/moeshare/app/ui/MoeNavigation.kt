package cc.moeshare.app.ui

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import java.util.UUID

enum class HomeTab(val label: String) {
    BOARDS("版块"),
    SEARCH("搜索"),
    PROFILE("我的")
}

@Immutable
sealed class MoeRoute {
    data object Home : MoeRoute()
    data class ThreadList(val fid: String, val title: String) : MoeRoute()
    data class ThreadDetail(val tid: String, val title: String, val boardName: String = "") : MoeRoute()
    data class SavedThreads(val initialTab: Int = 0) : MoeRoute()
    data class ImageViewer(val images: List<String>, val startIndex: Int = 0) : MoeRoute()
}

class NavStackEntry(
    val id: String = UUID.randomUUID().toString(),
    val route: MoeRoute
) : ViewModelStoreOwner {
    override val viewModelStore: ViewModelStore = ViewModelStore()
}

class MoeNavViewModel : ViewModel() {
    val backStack = mutableStateListOf(NavStackEntry(route = MoeRoute.Home))
    val currentTab = mutableStateOf(HomeTab.BOARDS)
    var isPopTransition: Boolean = false
        private set

    fun selectTab(tab: HomeTab) {
        currentTab.value = tab
        if (backStack.size > 1) {
            popToHome()
        }
    }

    fun push(route: MoeRoute) {
        if (backStack.lastOrNull()?.route == route) return
        isPopTransition = false
        backStack.add(NavStackEntry(route = route))
    }

    fun pop(): Boolean {
        if (backStack.size > 1) {
            isPopTransition = true
            val removed = backStack.removeAt(backStack.lastIndex)
            removed.viewModelStore.clear()
            return true
        }
        if (currentTab.value != HomeTab.BOARDS) {
            currentTab.value = HomeTab.BOARDS
            return true
        }
        return false
    }

    private fun popToHome() {
        isPopTransition = true
        while (backStack.size > 1) {
            val removed = backStack.removeAt(backStack.lastIndex)
            removed.viewModelStore.clear()
        }
    }

    override fun onCleared() {
        super.onCleared()
        for (entry in backStack) {
            entry.viewModelStore.clear()
        }
        backStack.clear()
    }
}
