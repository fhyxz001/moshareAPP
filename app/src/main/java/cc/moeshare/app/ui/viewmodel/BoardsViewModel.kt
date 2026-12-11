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
            categories = MoeParser.defaultCategories(requiresLogin = !session.hasLoginCookie()),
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
                    _uiState.value = _uiState.value.copy(
                        categories = data.categories.ifEmpty { MoeParser.defaultCategories(!loggedIn) },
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
