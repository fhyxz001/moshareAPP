package cc.moeshare.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import cc.moeshare.app.data.BoardCategory
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.data.MoeRepository
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.data.SiteStats
import cc.moeshare.app.data.ThreadItem
import cc.moeshare.app.net.WebSessionManager
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

data class BoardsUiState(
    val categories: List<BoardCategory> = emptyList(),
    val stats: SiteStats = SiteStats(),
    val announcements: List<ThreadItem> = emptyList(),
    val username: String = "访客",
    val isLoggedIn: Boolean = false,
    val isRefreshing: Boolean = false,
    val challengeUrl: String? = null,
    val errorMessage: String? = null
)

class BoardsViewModel(
    private val repository: MoeRepository,
    private val session: WebSessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        BoardsUiState(
            categories = filterAccessibleCategories(
                MoeParser.defaultCategories(requiresLogin = !session.hasLoginCookie()),
                isLoggedIn = session.hasLoginCookie()
            ),
            isLoggedIn = session.hasLoginCookie()
        )
    )
    val uiState: StateFlow<BoardsUiState> = _uiState.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            session.sessionState
                .drop(1)
                .distinctUntilChanged()
                .collect {
                    refresh()
                }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isRefreshing = true, errorMessage = null, challengeUrl = null)
            when (val res = repository.loadHome()) {
                is RepoResult.Success -> {
                    val data = res.data
                    val loggedIn = data.isLoggedIn || session.hasLoginCookie()
                    val rawCategories = data.categories.ifEmpty { MoeParser.defaultCategories(!loggedIn) }
                    val accessible = filterAccessibleCategories(rawCategories, loggedIn)
                    val expanded = expandSubBoards(accessible)
                    _uiState.value = _uiState.value.copy(
                        categories = expanded,
                        stats = data.stats,
                        announcements = data.announcements,
                        username = if (data.isLoggedIn) data.username else "访客",
                        isLoggedIn = loggedIn,
                        isRefreshing = false
                    )
                }
                is RepoResult.NeedsChallenge -> {
                    _uiState.value = _uiState.value.copy(
                        isRefreshing = false,
                        challengeUrl = res.targetUrl,
                        errorMessage = res.message
                    )
                }
                is RepoResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isRefreshing = false,
                        errorMessage = res.message
                    )
                }
            }
        }
    }

    fun dismissChallenge() {
        _uiState.value = _uiState.value.copy(challengeUrl = null)
    }

    private suspend fun expandSubBoards(categories: List<BoardCategory>): List<BoardCategory> =
        coroutineScope {
            categories.map { category ->
                async {
                    val expandedBoards = category.boards.map { board ->
                        async {
                            when (val res = repository.loadThreadList("https://moeshare.cc/thread.php?fid=${board.fid}", 1)) {
                                is RepoResult.Success -> res.data.subBoards.ifEmpty { listOf(board) }
                                else -> listOf(board)
                            }
                        }
                    }.awaitAll().flatten()
                    category.copy(boards = expandedBoards)
                }
            }.awaitAll()
        }

    private fun filterAccessibleCategories(
        categories: List<BoardCategory>,
        isLoggedIn: Boolean
    ): List<BoardCategory> {
        return categories.mapNotNull { category ->
            val accessibleBoards = category.boards.filter { board ->
                isLoggedIn || !board.requiresLogin
            }
            if (accessibleBoards.isEmpty()) null else category.copy(boards = accessibleBoards)
        }
    }

    class Factory(
        private val repository: MoeRepository,
        private val session: WebSessionManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BoardsViewModel(repository, session) as T
        }
    }
}
