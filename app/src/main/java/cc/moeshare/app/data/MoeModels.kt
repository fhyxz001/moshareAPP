package cc.moeshare.app.data

data class SiteStats(
    val todayPosts: String = "-",
    val yesterdayPosts: String = "-",
    val totalTopics: String = "-",
    val onlineUsers: String = "-"
)

data class ForumBoard(
    val fid: String,
    val name: String,
    val description: String = "",
    val todayCount: String = "",
    val topicAndPostCount: String = "",
    val lastPostTitle: String = "",
    val lastPostTime: String = "",
    val requiresLogin: Boolean = false
)

data class BoardCategory(
    val id: String,
    val title: String,
    val boards: List<ForumBoard>
)

data class HomeData(
    val categories: List<BoardCategory>,
    val stats: SiteStats,
    val username: String,
    val uid: String,
    val isLoggedIn: Boolean,
    val announcements: List<ThreadItem> = emptyList()
)

data class TopicFilter(
    val label: String,
    val url: String,
    val selected: Boolean = false
)

data class ThreadItem(
    val tid: String,
    val title: String,
    val url: String,
    val categoryTag: String = "",
    val author: String = "",
    val authorDate: String = "",
    val replies: String = "0",
    val views: String = "0",
    val lastPoster: String = "",
    val lastTime: String = "",
    val isSticky: Boolean = false,
    val isDigest: Boolean = false,
    val hasImage: Boolean = false,
    val isAnnouncement: Boolean = false,
    val boardName: String = "",
    val previewImages: List<String> = emptyList(),
    val previewChecked: Boolean = false
)

data class ThreadListResult(
    val boardTitle: String,
    val subBoards: List<ForumBoard>,
    val topicTypes: List<TopicFilter>,
    val tabs: List<TopicFilter>,
    val threads: List<ThreadItem>,
    val currentPage: Int,
    val totalPages: Int,
    val isLoggedIn: Boolean,
    val noticeMessage: String? = null
)

data class ResourceLink(
    val label: String,
    val url: String,
    val code: String = "",
    val isForumAttachment: Boolean = false
)

enum class BuyStatus {
    SUCCESS,
    NEEDS_CONFIRM,
    ERROR
}

data class BuyResponse(
    val status: BuyStatus,
    val message: String,
    val formAction: String = "",
    val formFields: Map<String, String> = emptyMap()
)

data class PostFloor(
    val pid: String,
    val author: String,
    val uid: String,
    val avatarUrl: String,
    val level: String,
    val floorLabel: String,
    val postTime: String,
    val contentHtml: String,
    val plainText: String,
    val images: List<String>,
    val resourceLinks: List<ResourceLink>,
    val hasPayWall: Boolean = false,
    val payHint: String = "",
    val buyActionUrl: String? = null
)

data class ThreadDetailResult(
    val tid: String,
    val fid: String,
    val title: String,
    val verifyHash: String,
    val currentPage: Int,
    val totalPages: Int,
    val posts: List<PostFloor>,
    val isLoggedIn: Boolean,
    val noticeMessage: String? = null
)

data class UserProfile(
    val isLoggedIn: Boolean,
    val username: String = "未登录访客",
    val uid: String = "",
    val avatarUrl: String = "",
    val userGroup: String = "",
    val mb: String = "-",
    val md: String = "-",
    val activeScore: String = "-",
    val treasury: String = "-",
    val yqbd: String = "-",
    val postCount: String = "-",
    val onlineHours: String = "-",
    val checkInDays: String = "-"
)
