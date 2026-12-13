package cc.moeshare.app.data

import androidx.compose.runtime.Immutable

@Immutable
data class SiteStats(
    val todayPosts: String = "-",
    val yesterdayPosts: String = "-",
    val totalTopics: String = "-",
    val onlineUsers: String = "-"
)

@Immutable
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

@Immutable
data class BoardCategory(
    val id: String,
    val title: String,
    val boards: List<ForumBoard>
)

@Immutable
data class HomeData(
    val categories: List<BoardCategory>,
    val stats: SiteStats,
    val username: String,
    val uid: String,
    val isLoggedIn: Boolean,
    val announcements: List<ThreadItem> = emptyList()
)

@Immutable
data class TopicFilter(
    val label: String,
    val url: String,
    val selected: Boolean = false
)

@Immutable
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

@Immutable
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

@Immutable
data class SearchResult(
    val items: List<ThreadItem>,
    val currentPage: Int = 1,
    val totalPages: Int = 1,
    val noticeMessage: String? = null,
    val pageUrls: Map<Int, String> = emptyMap()
)

enum class ResourceType(val displayName: String) {
    BAIDU("百度网盘"),
    QUARK("夸克网盘"),
    PAN115("115网盘"),
    ALIYUN("阿里云盘"),
    PIKPAK("PikPak"),
    MEGA("MEGA"),
    LANZOU("蓝奏云"),
    PAN123("123云盘"),
    UC("UC网盘"),
    CLOUD189("天翼云盘"),
    XUNLEI("迅雷云盘"),
    GOOGLE_DRIVE("Google Drive"),
    ONEDRIVE("OneDrive"),
    MAGNET("磁力链接"),
    ATTACHMENT("论坛附件下载"),
    OTHER("分享链接")
}

@Immutable
data class ResourceLink(
    val label: String,
    val url: String,
    val code: String = "",
    val isForumAttachment: Boolean = false,
    val type: ResourceType = ResourceType.OTHER,
    val extractPassword: String = ""
)

enum class BuyStatus {
    SUCCESS,
    NEEDS_CONFIRM,
    ERROR
}

@Immutable
data class BuyResponse(
    val status: BuyStatus,
    val message: String,
    val formAction: String = "",
    val formFields: Map<String, String> = emptyMap(),
    val useGet: Boolean = false
)

@Immutable
sealed class PostContentSegment {
    @Immutable
    data class HtmlText(val html: String) : PostContentSegment()

    @Immutable
    data class Quote(val text: String, val isPaywallHint: Boolean = false) : PostContentSegment()
}

@Immutable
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
    val buyActionUrl: String? = null,
    val segments: List<PostContentSegment> = emptyList(),
    val isFreePurchase: Boolean = false
)

@Immutable
data class ThreadDetailResult(
    val tid: String,
    val fid: String,
    val title: String,
    val verifyHash: String,
    val currentPage: Int,
    val totalPages: Int,
    val posts: List<PostFloor>,
    val isLoggedIn: Boolean,
    val noticeMessage: String? = null,
    val original: ThreadMetadata? = null
)

@Immutable
data class ThreadMetadata(
    val tid: String,
    val title: String,
    val uid: String,
    val author: String,
    val coverUrl: String
) {
    fun matches(post: PostFloor): Boolean {
        if (post.pid == "tpc") return true
        if (uid.isNotBlank() && uid != "0" && post.uid.isNotBlank() && post.uid != "0") {
            return uid == post.uid
        }
        return author.isNotBlank() && author != "匿名" && author == post.author
    }

    fun savedEntry(boardName: String) = SavedThreadEntry(
        tid, title, boardName, author, coverUrl, System.currentTimeMillis()
    )
}

@Immutable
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

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class ThreadViewMode {
    LIST,
    WATERFALL
}

@Immutable
data class SavedThreadEntry(
    val tid: String,
    val title: String,
    val boardName: String = "",
    val author: String = "",
    val coverUrl: String = "",
    val savedAtMillis: Long = 0L,
    val position: ReadingPosition? = null
)

@Immutable
data class ReadingPosition(val page: Int, val pid: String, val floorLabel: String) {
    fun resolveIndex(posts: List<PostFloor>): Int? {
        val index = posts.indexOfFirst { it.pid == pid }
        return index.takeIf { it >= 0 }
            ?: posts.indexOfFirst { floorLabel.isNotBlank() && it.floorLabel == floorLabel }.takeIf { it >= 0 }
    }
}
