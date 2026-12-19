package cc.moeshare.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.BuildConfig
import cc.moeshare.app.R
import cc.moeshare.app.data.ThemeMode
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.components.ImportCookieDialog
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale
import cc.moeshare.app.ui.theme.staggeredEntrance
import cc.moeshare.app.ui.viewmodel.ProfileViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onLogin: () -> Unit,
    onOpenDailyCheckIn: () -> Unit,
    onOpenSavedThreads: (initialTab: Int) -> Unit
) {
    val c = MoeTheme.colors
    val ctx = LocalContext.current
    val state by viewModel.uiState.collectAsState()

    var showImportCookie by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showProxyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (!msg.isNullOrEmpty()) {
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
            viewModel.consumeToast()
        }
    }

    if (showProxyDialog) {
        var proxyInput by remember(state.settings.proxyAddress) {
            mutableStateOf(state.settings.proxyAddress)
        }
        val cleanProxy = proxyInput.trim()
        val isProxyValid = cleanProxy.isEmpty() || cc.moeshare.app.MoeApp.parseHttpProxy(cleanProxy) != null
        AlertDialog(
            onDismissRequest = { showProxyDialog = false },
            title = { Text("HTTP 代理设置") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "输入局域网或本地 HTTP 代理地址（格式 IP:端口），留空则直连。",
                        color = c.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = proxyInput,
                        onValueChange = { proxyInput = it },
                        placeholder = { Text("例如 192.168.1.13:7890") },
                        isError = !isProxyValid,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!isProxyValid) {
                        Text(
                            text = "格式无效，请检查 IP 与端口号 (1-65535)",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = isProxyValid,
                    onClick = {
                        viewModel.setProxyAddress(cleanProxy)
                        showProxyDialog = false
                    }
                ) {
                    Text("保存")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.setProxyAddress("")
                        showProxyDialog = false
                    }
                ) {
                    Text("清除")
                }
            }
        )
    }

    if (showImportCookie) {
        ImportCookieDialog(
            initialCookie = viewModel.getSavedCookieRaw(),
            initialUserAgent = viewModel.getSavedUaRaw(),
            onDismiss = { showImportCookie = false },
            onConfirm = { ck, ua ->
                showImportCookie = false
                viewModel.importCookie(ck, ua)
            }
        )
    }

    state.updateInfo?.let { info ->
        AlertDialog(
            onDismissRequest = { viewModel.dismissUpdateDialog() },
            title = { Text("发现新版本 v${info.latestVersion}", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    text = info.releaseNotes.ifBlank { "当前版本：v${BuildConfig.VERSION_NAME}\n可前往 GitHub 发布页查看并下载最新版本。" },
                    style = MaterialTheme.typography.bodySmall,
                    color = c.textSecondary
                )
            },
            confirmButton = {
                val targetUrl = info.downloadUrl ?: info.releaseUrl
                Button(
                    onClick = {
                        viewModel.dismissUpdateDialog()
                        runCatching {
                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = MaterialTheme.colorScheme.onPrimary)
                ) {
                    Text(if (info.downloadUrl != null) "下载 APK" else "前往发布页")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUpdateDialog() }) {
                    Text("稍后再说")
                }
            }
        )
    }

    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            title = { Text("清除登录状态", style = MaterialTheme.typography.titleMedium) },
            text = { Text("确定要退出登录并清除本地保存的 Cookie 吗？", style = MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutConfirm = false
                        viewModel.logout()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("确定清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("取消") }
            }
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
    ) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)
        val isCompact = widthClass.isCompact
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(color = c.header) {
                Column {
                    Row(
                        modifier = Modifier
                            .statusBarsPadding()
                            .fillMaxWidth()
                            .padding(start = widthClass.pagePadding, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "个人中心",
                            color = c.textPrimary,
                            style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { viewModel.refreshProfile() },
                            enabled = !state.isSyncing
                        ) {
                            if (state.isSyncing) {
                                CircularProgressIndicator(
                                    color = c.action,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "同步个人资料",
                                    tint = c.action,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = c.border)
                }
            }

            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(widthClass.pagePadding),
                    verticalArrangement = Arrangement.spacedBy(widthClass.itemSpacing),
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()
                ) {
                    item(key = "hero") {
                        val hasSession = state.profile.isLoggedIn
                        val avatarSize = if (isCompact) 46.dp else 56.dp
                        ProfileSection(modifier = Modifier.staggeredEntrance("hero", 0)) {
                            Row(
                                modifier = Modifier.padding(if (isCompact) 14.dp else 18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(avatarSize + 4.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(listOf(c.action, c.accent))
                                        )
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx)
                                            .data(state.profile.avatarUrl.ifEmpty { R.mipmap.ic_launcher_round })
                                            .crossfade(true)
                                            .error(R.mipmap.ic_launcher_round)
                                            .placeholder(R.mipmap.ic_launcher_round)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(avatarSize)
                                            .clip(CircleShape)
                                            .background(c.surface)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = state.profile.username,
                                        color = c.textPrimary,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = if (state.profile.isLoggedIn) {
                                        buildString {
                                            append("UID ${state.profile.uid}")
                                            if (state.profile.userGroup.isNotEmpty()) append(" · ${state.profile.userGroup}")
                                        }
                                    } else {
                                        state.syncStatusHint ?: "登录后可浏览全部漫画版块"
                                    }
                                    Text(meta, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                                }
                                val ctaInteraction = remember { MutableInteractionSource() }
                                Button(
                                    onClick = if (hasSession) onOpenDailyCheckIn else onLogin,
                                    interactionSource = ctaInteraction,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = c.action,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(
                                        horizontal = if (isCompact) 10.dp else 12.dp,
                                        vertical = 6.dp
                                    ),
                                    modifier = Modifier.pressScale(ctaInteraction, 0.94f)
                                ) {
                                    Text(
                                        text = if (hasSession) "每日打卡" else "登录",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1
                                    )
                                }
                            }
                            HorizontalDivider(color = c.border)
                            Row(
                                modifier = Modifier.fillMaxWidth().staggeredEntrance("library", 1),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LibraryQuickCard(
                                    icon = Icons.Rounded.Bookmark,
                                    title = "我的收藏",
                                    subtitle = "${state.bookmarksCount} 篇主题",
                                    onClick = { onOpenSavedThreads(0) },
                                    modifier = Modifier.weight(1f)
                                )
                                VerticalDivider(modifier = Modifier.height(30.dp), color = c.border)
                                LibraryQuickCard(
                                    icon = Icons.Rounded.History,
                                    title = "最近浏览",
                                    subtitle = "${state.historyCount} 条足迹",
                                    onClick = { onOpenSavedThreads(1) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    item(key = "preferences") {
                        ProfileSection(
                            title = "外观与阅读",
                            modifier = Modifier.staggeredEntrance("preferences", 2)
                        ) {
                            PreferenceSelector(
                                title = "主题模式",
                                options = if (isCompact) {
                                    listOf(ThemeMode.SYSTEM to "系统", ThemeMode.LIGHT to "浅色", ThemeMode.DARK to "深色")
                                } else {
                                    listOf(ThemeMode.SYSTEM to "跟随系统", ThemeMode.LIGHT to "浅色", ThemeMode.DARK to "深色")
                                },
                                selected = state.settings.themeMode,
                                onSelect = { viewModel.setThemeMode(it) }
                            )
                            PreferenceSelector(
                                title = "帖子默认视图",
                                options = if (isCompact) {
                                    listOf(ThreadViewMode.WATERFALL to "瀑布流", ThreadViewMode.LIST to "列表")
                                } else {
                                    listOf(ThreadViewMode.WATERFALL to "瀑布流画廊", ThreadViewMode.LIST to "紧凑列表")
                                },
                                selected = state.settings.viewMode,
                                onSelect = { viewModel.setViewMode(it) }
                            )
                        }
                    }
                    item(key = "network") {
                        ProfileSection(
                            title = "网络连接",
                            modifier = Modifier.staggeredEntrance("network", 3)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .toggleable(
                                        value = state.settings.dohEnabled,
                                        role = Role.Switch,
                                        onValueChange = { viewModel.setDohEnabled(it) }
                                    )
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Rounded.Dns, null, Modifier.size(20.dp), tint = c.action)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("DoH 加密解析", color = c.textPrimary, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "使用阿里 DoH，失败时自动切回系统 DNS",
                                        color = c.textSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Switch(checked = state.settings.dohEnabled, onCheckedChange = null)
                            }
                            HorizontalDivider(color = c.border, modifier = Modifier.padding(start = 48.dp))
                            SettingsActionRow(
                                icon = Icons.Rounded.Public,
                                iconTint = c.action,
                                title = "HTTP 代理",
                                subtitle = state.settings.proxyAddress.ifEmpty { "未配置（直连）" },
                                onClick = { showProxyDialog = true }
                            )
                        }
                    }
                    item(key = "application") {
                        ProfileSection(
                            title = "应用管理",
                            modifier = Modifier.staggeredEntrance("application", 4)
                        ) {
                            SettingsActionRow(
                                icon = Icons.Rounded.CleaningServices,
                                iconTint = c.action,
                                title = "清理本地缓存",
                                subtitle = state.cacheSummary,
                                onClick = { viewModel.clearAllCache() }
                            )
                            HorizontalDivider(color = c.border, modifier = Modifier.padding(start = 48.dp))
                            SettingsActionRow(
                                icon = Icons.Rounded.SystemUpdate,
                                iconTint = c.action,
                                title = "检查更新",
                                subtitle = if (state.isCheckingUpdate) "正在检查更新…" else "当前版本 v${BuildConfig.VERSION_NAME}",
                                onClick = { viewModel.checkForUpdate() }
                            )
                            if (state.profile.isLoggedIn || state.hasCookie) {
                                HorizontalDivider(color = c.border, modifier = Modifier.padding(start = 48.dp))
                                SettingsActionRow(
                                    icon = Icons.AutoMirrored.Rounded.Logout,
                                    iconTint = MaterialTheme.colorScheme.error,
                                    title = "退出登录并清除 Cookie",
                                    onClick = { showLogoutConfirm = true }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MoeTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                color = c.textSecondary,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp, bottom = 8.dp)
            )
        }
        Surface(
            color = c.surface,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, c.border),
            shadowElevation = if (title == null) 1.dp else 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth(), content = content)
        }
    }
}

@Composable
private fun <T> PreferenceSelector(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val c = MoeTheme.colors
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(title, color = c.textPrimary, style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            options.forEachIndexed { index, (value, label) ->
                SegmentedButton(
                    selected = selected == value,
                    onClick = { onSelect(value) },
                    shape = SegmentedButtonDefaults.itemShape(index, options.size, RoundedCornerShape(9.dp)),
                    colors = SegmentedButtonDefaults.colors(
                        activeContainerColor = c.actionSoft,
                        activeContentColor = c.action,
                        inactiveContainerColor = c.surface,
                        inactiveContentColor = c.textSecondary,
                        activeBorderColor = c.action,
                        inactiveBorderColor = c.border
                    ),
                    icon = {}
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun LibraryQuickCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.pressScale(interaction, 0.96f),
        color = c.surface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, Modifier.size(20.dp), tint = c.action)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit
) {
    val c = MoeTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
            .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = iconTint)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = c.textPrimary,
                style = MaterialTheme.typography.titleSmall
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    text = subtitle,
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = c.textMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
