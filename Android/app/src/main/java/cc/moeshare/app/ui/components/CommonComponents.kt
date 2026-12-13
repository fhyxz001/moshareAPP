package cc.moeshare.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cc.moeshare.app.data.ThreadViewMode
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.pressScale

@Composable
fun MoeBrandMark(
    size: Dp = 30.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(7.dp))
            .background(MoeTheme.colors.action),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "M",
            color = MaterialTheme.colorScheme.onPrimary,
            fontSize = 15.sp,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun MoePillBadge(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun ViewModeToggleChip(
    viewMode: ThreadViewMode,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val isWaterfall = viewMode == ThreadViewMode.WATERFALL
    val interaction = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .pressScale(interaction, targetScale = 0.94f)
            .clip(RoundedCornerShape(9.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onToggle),
        color = c.surfaceAlt,
        border = BorderStroke(1.dp, c.border),
        shape = RoundedCornerShape(9.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AnimatedContent(
                targetState = isWaterfall,
                transitionSpec = { (fadeIn(tween(150)) + scaleIn(tween(150))) togetherWith fadeOut(tween(120)) },
                label = "view_mode_icon"
            ) { wf ->
                Icon(
                    imageVector = if (wf) Icons.Rounded.GridView else Icons.Rounded.ViewAgenda,
                    contentDescription = null,
                    tint = c.action,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = if (isWaterfall) "瀑布流" else "列表",
                color = c.textPrimary,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(10.dp)
) {
    val c = MoeTheme.colors
    val base = c.surfaceAlt
    val highlight = if (c.isDark) c.border else c.surface

    val transition = rememberInfiniteTransition(label = "shimmer")
    val shift by transition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_shift"
    )

    val brush = Brush.linearGradient(
        colors = listOf(base, highlight.copy(alpha = 0.72f), base),
        start = Offset(shift, shift * 0.25f),
        end = Offset(shift + 340f, shift * 0.25f + 120f)
    )

    Box(
        modifier = modifier
            .clip(shape)
            .background(brush)
    )
}

@Composable
fun NoticeCard(
    message: String,
    primaryButtonLabel: String = "原网页打开 / 登录",
    onPrimaryClick: () -> Unit,
    onRetryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(c.actionSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = message,
                    color = c.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onPrimaryClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = c.action,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = primaryButtonLabel, style = MaterialTheme.typography.labelMedium)
                }

                if (onRetryClick != null) {
                    OutlinedButton(
                        onClick = onRetryClick,
                        border = BorderStroke(1.dp, c.border),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = c.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "刷新重试",
                            color = c.textPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BottomPagerBar(
    currentPage: Int,
    totalPages: Int,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onJumpPage: (Int) -> Unit,
    trailingAction: (@Composable RowScope.() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    var showJumpDialog by remember { mutableStateOf(false) }

    if (showJumpDialog && totalPages > 1) {
        PageJumpDialog(
            currentPage = currentPage,
            totalPages = totalPages,
            onDismiss = { showJumpDialog = false },
            onConfirmPage = { target ->
                showJumpDialog = false
                if (target != currentPage) onJumpPage(target)
            }
        )
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.surface,
        border = BorderStroke(0.5.dp, c.border)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompact = maxWidth < 360.dp
            Row(
                modifier = Modifier
                    .navigationBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = if (isCompact) 6.dp else 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onPrevPage,
                    enabled = currentPage > 1,
                    contentPadding = PaddingValues(horizontal = if (isCompact) 6.dp else 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isCompact) "上" else "上页",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .clickable(enabled = totalPages > 1) { showJumpDialog = true },
                    color = c.surfaceAlt,
                    shape = RoundedCornerShape(9.dp)
                ) {
                    Text(
                        text = "$currentPage / $totalPages",
                        color = c.textSecondary,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = if (isCompact) 10.dp else 14.dp, vertical = 6.dp)
                    )
                }

                TextButton(
                    onClick = onNextPage,
                    enabled = currentPage < totalPages,
                    contentPadding = PaddingValues(horizontal = if (isCompact) 6.dp else 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isCompact) "下" else "下页",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (trailingAction != null) {
                    Spacer(modifier = Modifier.weight(1f))
                    trailingAction()
                } else if (!isCompact) {
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = if (totalPages > 1) "点击页码跳转" else "共 1 页",
                        color = c.textMuted,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PageJumpDialog(
    currentPage: Int,
    totalPages: Int,
    onDismiss: () -> Unit,
    onConfirmPage: (Int) -> Unit
) {
    val c = MoeTheme.colors
    var input by remember { mutableStateOf(currentPage.toString()) }

    fun submit() {
        val target = input.trim().toIntOrNull()?.coerceIn(1, totalPages) ?: currentPage
        onConfirmPage(target)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("跳转页码", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "当前第 $currentPage 页，共 $totalPages 页",
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { s -> input = s.filter(Char::isDigit).take(5) },
                    label = { Text("目标页码 (1 - $totalPages)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val quickTargets = listOf(
                        "首页" to 1,
                        "-5页" to (currentPage - 5).coerceAtLeast(1),
                        "+5页" to (currentPage + 5).coerceAtMost(totalPages),
                        "末页" to totalPages
                    )
                    for ((label, page) in quickTargets) {
                        OutlinedButton(
                            onClick = { onConfirmPage(page) },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(text = label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { submit() },
                colors = ButtonDefaults.buttonColors(containerColor = c.action)
            ) {
                Text("跳转")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

@Composable
fun ScrollToTopPill(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val interaction = remember { MutableInteractionSource() }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.85f),
        exit = fadeOut(tween(150)) + scaleOut(tween(150), targetScale = 0.85f),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .pressScale(interaction, targetScale = 0.93f)
                .clip(RoundedCornerShape(9.dp))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick),
            color = c.surface.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, c.border),
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(9.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = "回到顶部",
                    tint = c.action,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "顶部",
                    color = c.textPrimary,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}
