package cc.moeshare.app.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cc.moeshare.app.BuildConfig
import cc.moeshare.app.R
import cc.moeshare.app.data.ThemeMode
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.components.ImportCookieDialog
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.viewmodel.ProfileViewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    onOpenWebLogin: () -> Unit,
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
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setProxyAddress(proxyInput)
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
                    colors = ButtonDefaults.buttonColors(containerColor = c.orange, contentColor = Color.White)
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
                    colors = ButtonDefaults.buttonColors(containerColor = c.sticky, contentColor = Color.White)
                ) {
                    Text("确定清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) { Text("取消") }
            }
        )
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
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "个人中心",
                        color = c.textPrimary,
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.isSyncing) {
                        CircularProgressIndicator(
                            color = c.orange,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        IconButton(
                            onClick = { viewModel.refreshProfile() },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "同步个人资料",
                                tint = c.textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                HorizontalDivider(color = c.border)
            }
        }

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                // Hero Profile Card
                item(key = "hero") {
                    Surface(
                        color = c.surface,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(modifier = Modifier.fillMaxWidth()) {
                                // Subtle Starry Backdrop in Dark Mode / Warm Tint in Light Mode
                                if (c.isDark) {
                                    Image(
                                        painter = painterResource(R.drawable.moeshare_starry_bg),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        alpha = 0.28f,
                                        modifier = Modifier.matchParentSize()
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    listOf(
                                                        c.orangeSoft.copy(alpha = 0.5f),
                                                        c.tealSoft.copy(alpha = 0.5f)
                                                    )
                                                )
                                            )
                                    )
                                }

                                Row(
                                    modifier = Modifier.padding(18.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(ctx)
                                            .data(state.profile.avatarUrl.ifEmpty { R.mipmap.ic_launcher_round })
                                            .crossfade(true)
                                            .error(R.mipmap.ic_launcher_round)
                                            .placeholder(R.mipmap.ic_launcher_round)
                                            .build(),
                                        contentDescription = state.profile.username,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(c.surface)
                                    )

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.profile.username,
                                            color = c.textPrimary,
                                            style = MaterialTheme.typography.titleLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val meta = if (state.profile.isLoggedIn) {
                                            buildString {
                                                append("UID ${state.profile.uid}")
                                                if (state.profile.userGroup.isNotEmpty()) append(" · ${state.profile.userGroup}")
                                            }
                                        } else {
                                            state.syncStatusHint ?: "登录或导入 Cookie 解锁全部漫画版块"
                                        }
                                        Text(
                                            text = meta,
                                            color = c.textSecondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }

                                    if (!state.profile.isLoggedIn && !state.hasCookie) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = onOpenWebLogin,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = c.orange,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("登录", style = MaterialTheme.typography.labelMedium)
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = onOpenDailyCheckIn,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = c.teal,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text("每日打卡", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // My Library Row: Bookmarks & History
                item(key = "library") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LibraryQuickCard(
                            icon = Icons.Rounded.Bookmark,
                            iconTint = c.orange,
                            title = "我的收藏",
                            subtitle = "${state.bookmarksCount} 篇主题",
                            onClick = { onOpenSavedThreads(0) },
                            modifier = Modifier.weight(1f)
                        )
                        LibraryQuickCard(
                            icon = Icons.Rounded.History,
                            iconTint = c.teal,
                            title = "最近浏览",
                            subtitle = "${state.historyCount} 条足迹",
                            onClick = { onOpenSavedThreads(1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Appearance & Functional Preferences Card
                item(key = "preferences") {
                    Surface(
                        color = c.surface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, c.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Text(
                                text = "外观与偏好",
                                color = c.textMuted,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 8.dp)
                            )

                            // Theme Mode Segmented Selector
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "主题模式",
                                    color = c.textPrimary,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    val modes = listOf(
                                        ThemeMode.SYSTEM to "跟随系统",
                                        ThemeMode.LIGHT to "纯白日间",
                                        ThemeMode.DARK to "星空暗夜"
                                    )
                                    modes.forEachIndexed { idx, (mode, label) ->
                                        SegmentedButton(
                                            selected = state.settings.themeMode == mode,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = c.orangeSoft,
                                                activeContentColor = c.orange,
                                                inactiveContainerColor = c.surfaceAlt,
                                                inactiveContentColor = c.textSecondary
                                            )
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Default View Mode Selector
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "帖子默认视图",
                                    color = c.textPrimary,
                                    style = MaterialTheme.typography.titleSmall
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    val viewModes = listOf(
                                        ThreadViewMode.WATERFALL to "瀑布流画廊",
                                        ThreadViewMode.LIST to "紧凑列表"
                                    )
                                    viewModes.forEachIndexed { idx, (vmMode, label) ->
                                        SegmentedButton(
                                            selected = state.settings.viewMode == vmMode,
                                            onClick = { viewModel.setViewMode(vmMode) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, viewModes.size),
                                            colors = SegmentedButtonDefaults.colors(
                                                activeContainerColor = c.tealSoft,
                                                activeContentColor = c.teal,
                                                inactiveContainerColor = c.surfaceAlt,
                                                inactiveContentColor = c.textSecondary
                                            )
                                        ) {
                                            Text(label, style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = c.border, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { viewModel.setDohEnabled(!state.settings.dohEnabled) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Dns,
                                    contentDescription = null,
                                    tint = c.teal,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "DoH 加密解析加速",
                                        color = c.textPrimary,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                    )
                                    Text(
                                        text = "使用阿里 DoH 加速域名解析，失败自动回退系统 DNS",
                                        color = c.textMuted,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Switch(
                                    checked = state.settings.dohEnabled,
                                    onCheckedChange = { viewModel.setDohEnabled(it) }
                                )
                            }

                            HorizontalDivider(color = c.border, modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsActionRow(
                                icon = Icons.Rounded.Public,
                                iconTint = c.teal,
                                title = "HTTP 代理",
                                subtitle = state.settings.proxyAddress.ifEmpty { "未配置（直连）" },
                                onClick = { showProxyDialog = true }
                            )

                            HorizontalDivider(color = c.border, modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsActionRow(
                                icon = Icons.Rounded.CleaningServices,
                                iconTint = c.teal,
                                title = "清理本地缓存",
                                onClick = { viewModel.clearAllCache() }
                            )

                            HorizontalDivider(color = c.border, modifier = Modifier.padding(horizontal = 16.dp))

                            SettingsActionRow(
                                icon = Icons.Rounded.SystemUpdate,
                                iconTint = c.orange,
                                title = "检查更新",
                                onClick = { viewModel.checkForUpdate() }
                            )

                            if (state.profile.isLoggedIn || state.hasCookie) {
                                HorizontalDivider(color = c.border, modifier = Modifier.padding(horizontal = 16.dp))
                                SettingsActionRow(
                                    icon = Icons.AutoMirrored.Rounded.Logout,
                                    iconTint = c.sticky,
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
private fun ProfileStatBox(
    label: String,
    value: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    Surface(
        color = c.surfaceAlt,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = valueColor,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = c.textSecondary,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
            )
        }
    }
}

@Composable
private fun LibraryQuickCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = c.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = subtitle,
                    color = c.textMuted,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }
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
