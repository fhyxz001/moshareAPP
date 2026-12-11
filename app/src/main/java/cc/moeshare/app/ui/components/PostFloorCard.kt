package cc.moeshare.app.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.URLSpan
import android.text.style.UnderlineSpan
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.text.HtmlCompat
import cc.moeshare.app.R
import cc.moeshare.app.data.PostContentSegment
import cc.moeshare.app.data.PostFloor
import cc.moeshare.app.data.ResourceLink
import cc.moeshare.app.data.ResourceType
import cc.moeshare.app.ui.theme.MoeTheme
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest

@Composable
fun PostFloorCard(
    post: PostFloor,
    isPurchasing: Boolean,
    onImageClick: (images: List<String>, index: Int) -> Unit,
    onBuyClick: (PostFloor) -> Unit,
    onQuoteReplyClick: (PostFloor) -> Unit,
    onLinkClick: (String) -> Unit,
    onResourceOpenClick: (ResourceLink) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MoeTheme.colors
    val ctx = LocalContext.current
    val isOp = post.floorLabel == "楼主"

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = c.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, if (isOp) c.orange.copy(alpha = 0.28f) else c.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Author Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(ctx)
                        .data(post.avatarUrl.ifEmpty { R.mipmap.ic_launcher_round })
                        .crossfade(true)
                        .error(R.mipmap.ic_launcher_round)
                        .placeholder(R.mipmap.ic_launcher_round)
                        .build(),
                    contentDescription = post.author,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.surfaceAlt)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = post.author,
                            color = c.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (post.level.isNotEmpty()) {
                            MoePillBadge(
                                text = post.level,
                                containerColor = c.tealSoft,
                                contentColor = c.teal
                            )
                        }
                    }
                    if (post.postTime.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = post.postTime,
                            color = c.textMuted,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal)
                        )
                    }
                }

                if (post.plainText.isNotBlank()) {
                    IconButton(
                        onClick = {
                            copyToClipboard(ctx, post.plainText)
                            Toast.makeText(ctx, "已复制楼层文本", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "复制正文",
                            tint = c.textMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                TextButton(
                    onClick = { onQuoteReplyClick(post) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = "引用回复",
                        tint = c.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = "引用",
                        color = c.textSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                MoePillBadge(
                    text = post.floorLabel,
                    containerColor = if (isOp) c.orangeSoft else c.surfaceAlt,
                    contentColor = if (isOp) c.orange else c.textSecondary
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = c.border
            )

            // Structured Content Segments
            val segments = remember(post.pid, post.segments, post.contentHtml) {
                if (post.segments.isNotEmpty()) {
                    post.segments
                } else if (post.contentHtml.isNotBlank()) {
                    listOf(PostContentSegment.HtmlText(post.contentHtml))
                } else {
                    emptyList()
                }
            }

            SelectionContainer {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (seg in segments) {
                        when (seg) {
                            is PostContentSegment.Quote -> {
                                Surface(
                                    color = c.surfaceAlt,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .height(IntrinsicSize.Min)
                                            .padding(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .fillMaxHeight()
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(c.teal)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = seg.text,
                                            color = c.textSecondary,
                                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                            is PostContentSegment.HtmlText -> {
                                val annotated = remember(seg.html, c.link, c.orange) {
                                    htmlToAnnotatedString(
                                        html = seg.html,
                                        linkColor = c.link,
                                        onUrlTap = { url ->
                                            if (url.contains("action=buy", ignoreCase = true) ||
                                                url.contains("pw_ajax.php", ignoreCase = true)
                                            ) {
                                                onBuyClick(post)
                                            } else {
                                                onLinkClick(url)
                                            }
                                        }
                                    )
                                }
                                if (annotated.isNotEmpty()) {
                                    Text(
                                        text = annotated,
                                        color = c.textPrimary,
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Inline Image Gallery Strip
            if (post.images.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (post.images.size > 1) {
                        Text(
                            text = "附图预览 · 共 ${post.images.size} 张（点击可缩放翻页）",
                            color = c.textMuted,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    post.images.take(16).forEachIndexed { idx, imgUrl ->
                        SubcomposeAsyncImage(
                            model = imgUrl,
                            contentDescription = "帖子附图 ${idx + 1}",
                            contentScale = ContentScale.Fit,
                            loading = {
                                ShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(210.dp),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 100.dp, max = 440.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceAlt)
                                .clickable { onImageClick(post.images, idx) }
                        )
                    }
                }
            }

            // Resource Link Vault
            if (post.resourceLinks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                ResourceVaultSection(
                    links = post.resourceLinks,
                    onCopy = { label, text ->
                        copyToClipboard(ctx, text)
                        Toast.makeText(ctx, "已复制 $label", Toast.LENGTH_SHORT).show()
                    },
                    onOpen = onResourceOpenClick
                )
            }

            // Paywall / Purchase Card
            if (post.hasPayWall) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = c.orangeSoft,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, c.orange.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LockOpen,
                                contentDescription = null,
                                tint = c.orange,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (post.payHint.isNotEmpty()) {
                                    "本楼层包含付费隐藏资源 · 售价 ${post.payHint}"
                                } else {
                                    "本楼层包含隐藏资源，购买后即可查看链接"
                                },
                                color = c.textPrimary,
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Button(
                            onClick = { onBuyClick(post) },
                            enabled = !isPurchasing,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.orange,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isPurchasing) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("正在解锁...")
                            } else {
                                Text(
                                    text = if (post.payHint.isNotEmpty()) "立即购买解锁 (${post.payHint})" else "购买并解锁下载链接",
                                    fontWeight = FontWeight.SemiBold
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
private fun ResourceVaultSection(
    links: List<ResourceLink>,
    onCopy: (label: String, text: String) -> Unit,
    onOpen: (ResourceLink) -> Unit
) {
    val c = MoeTheme.colors
    Surface(
        color = c.tealSoft.copy(alpha = 0.72f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, c.teal.copy(alpha = 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    tint = c.teal,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "已识别资源链接（共 ${links.size} 个）",
                    color = c.teal,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.weight(1f)
                )
                val shareableLinks = links.filter { !it.isForumAttachment }
                if (shareableLinks.size > 1) {
                    TextButton(
                        onClick = {
                            val allText = shareableLinks.joinToString("\n") { res ->
                                buildString {
                                    append("${res.label}: ${res.url}")
                                    if (res.code.isNotEmpty()) append(" 提取码: ${res.code}")
                                    if (res.extractPassword.isNotEmpty()) append(" 解压密码: ${res.extractPassword}")
                                }
                            }
                            onCopy("全部 ${shareableLinks.size} 个链接", allText)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("复制全部", color = c.teal, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            for (res in links) {
                val badgeColor = resourceAccentColor(res.type, c.teal, c.orange)
                Surface(
                    color = c.surface,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, c.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = badgeColor.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (res.isForumAttachment) Icons.Rounded.Download else Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = badgeColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = res.label,
                                        color = badgeColor,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            if (!res.isForumAttachment) {
                                TextButton(
                                    onClick = {
                                        val payload = buildString {
                                            append(res.url)
                                            if (res.code.isNotEmpty()) append(" 提取码: ${res.code}")
                                            if (res.extractPassword.isNotEmpty()) append(" 解压密码: ${res.extractPassword}")
                                        }
                                        onCopy("${res.label}链接", payload)
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = c.teal,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("复制", color = c.teal, style = MaterialTheme.typography.labelSmall)
                                }
                            }

                            IconButton(
                                onClick = { onOpen(res) },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "打开链接",
                                    tint = c.textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        Text(
                            text = res.url,
                            color = c.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (res.code.isNotEmpty() || res.extractPassword.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (res.code.isNotEmpty()) {
                                    Surface(
                                        color = c.surfaceAlt,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onCopy("提取码 ${res.code}", res.code) }
                                    ) {
                                        Text(
                                            text = "提取码: ${res.code} (点击复制)",
                                            color = c.textPrimary,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (res.extractPassword.isNotEmpty()) {
                                    Surface(
                                        color = c.orangeSoft,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onCopy("解压密码", res.extractPassword) }
                                    ) {
                                        Text(
                                            text = "解压密码: ${res.extractPassword}",
                                            color = c.orange,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resourceAccentColor(type: ResourceType, defaultTeal: Color, defaultOrange: Color): Color =
    when (type) {
        ResourceType.BAIDU -> Color(0xFF06A7FF)
        ResourceType.QUARK -> Color(0xFF4F46E5)
        ResourceType.PAN115 -> Color(0xFF2563EB)
        ResourceType.ALIYUN -> Color(0xFF6366F1)
        ResourceType.PIKPAK -> Color(0xFF7C3AED)
        ResourceType.MEGA -> Color(0xFFDC2626)
        ResourceType.LANZOU -> Color(0xFF059669)
        ResourceType.PAN123 -> Color(0xFF0284C7)
        ResourceType.MAGNET -> defaultOrange
        else -> defaultTeal
    }

private fun copyToClipboard(ctx: Context, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("MoeShareResource", text))
}

private fun htmlToAnnotatedString(
    html: String,
    linkColor: Color,
    onUrlTap: (String) -> Unit
): AnnotatedString {
    val spanned: Spanned = HtmlCompat.fromHtml(html, HtmlCompat.FROM_HTML_MODE_COMPACT)
    val rawText = spanned.toString()
    val trimStart = rawText.indexOfFirst { !it.isWhitespace() }.let { if (it < 0) rawText.length else it }
    val trimEnd = rawText.indexOfLast { !it.isWhitespace() }.let { if (it < 0) trimStart else it + 1 }
    if (trimStart >= trimEnd) return AnnotatedString("")

    val trimmedText = rawText.substring(trimStart, trimEnd)
    return buildAnnotatedString {
        append(trimmedText)
        val spans = spanned.getSpans(trimStart, trimEnd, Any::class.java)
        for (span in spans) {
            val s = (spanned.getSpanStart(span) - trimStart).coerceIn(0, trimmedText.length)
            val e = (spanned.getSpanEnd(span) - trimStart).coerceIn(0, trimmedText.length)
            if (s >= e) continue
            when (span) {
                is StyleSpan -> when (span.style) {
                    Typeface.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, e)
                    Typeface.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, e)
                    Typeface.BOLD_ITALIC -> addStyle(
                        SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic),
                        s,
                        e
                    )
                }
                is UnderlineSpan -> addStyle(SpanStyle(textDecoration = TextDecoration.Underline), s, e)
                is StrikethroughSpan -> addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), s, e)
                is ForegroundColorSpan -> addStyle(SpanStyle(color = Color(span.foregroundColor)), s, e)
                is URLSpan -> {
                    val url = span.url.orEmpty()
                    addLink(
                        LinkAnnotation.Url(
                            url = url,
                            styles = TextLinkStyles(
                                style = SpanStyle(
                                    color = linkColor,
                                    textDecoration = TextDecoration.Underline
                                )
                            ),
                            linkInteractionListener = { onUrlTap(url) }
                        ),
                        s,
                        e
                    )
                }
            }
        }
    }
}
