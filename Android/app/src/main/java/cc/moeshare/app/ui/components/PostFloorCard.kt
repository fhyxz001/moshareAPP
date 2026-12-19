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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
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
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.pressScale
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
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, c.border),
        shadowElevation = if (isOp) 1.dp else 0.dp
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompactCard = maxWidth < 340.dp
            Column(modifier = Modifier.padding(if (isCompactCard) 12.dp else 16.dp)) {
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
                            .size(if (isCompactCard) 34.dp else 40.dp)
                            .clip(CircleShape)
                            .background(c.surfaceAlt)
                    )

                    Spacer(modifier = Modifier.width(if (isCompactCard) 8.dp else 10.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = post.author,
                                modifier = Modifier.weight(1f, fill = false),
                                color = c.textPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (post.level.isNotEmpty()) {
                                MoePillBadge(
                                    text = post.level,
                                    containerColor = c.surfaceAlt,
                                    contentColor = c.textSecondary,
                                    modifier = Modifier.widthIn(max = if (isCompactCard) 72.dp else 108.dp)
                                )
                            }
                        }
                        if (post.postTime.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = post.postTime,
                                color = c.textMuted,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val btnSize = if (isCompactCard) 34.dp else 40.dp
                    if (post.plainText.isNotBlank()) {
                        IconButton(
                            onClick = {
                                copyToClipboard(ctx, post.plainText)
                                Toast.makeText(ctx, "已复制楼层文本", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(btnSize)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "复制正文",
                                tint = c.textSecondary,
                                modifier = Modifier.size(if (isCompactCard) 15.dp else 17.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = { onQuoteReplyClick(post) },
                        modifier = Modifier.size(btnSize)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = "引用回复",
                            tint = c.textSecondary,
                            modifier = Modifier.size(if (isCompactCard) 18.dp else 20.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(if (isCompactCard) 2.dp else 4.dp))

                    MoePillBadge(
                        text = post.floorLabel,
                        containerColor = if (isOp) c.actionSoft else c.surfaceAlt,
                        contentColor = if (isOp) c.action else c.textSecondary
                    )
                }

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

                if (segments.isNotEmpty()) Spacer(modifier = Modifier.height(14.dp))
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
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
                                                .padding(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .width(3.dp)
                                                    .fillMaxHeight()
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(if (seg.isPaywallHint) c.accent else c.border)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = seg.text,
                                                color = c.textSecondary,
                                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                                is PostContentSegment.HtmlText -> {
                                    val annotated = remember(seg.html, c.link) {
                                        htmlToAnnotatedString(
                                            html = seg.html,
                                            linkColor = c.link,
                                            onUrlTap = onLinkClick
                                        )
                                    }
                                    if (annotated.isNotEmpty()) {
                                        Text(
                                            text = annotated,
                                            color = c.textPrimary,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp, lineHeight = 27.sp)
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
                                text = "附图 ${post.images.size} 张 · 点按查看大图",
                                color = c.textMuted,
                                style = MaterialTheme.typography.bodySmall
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
                                    .border(0.5.dp, c.border, RoundedCornerShape(12.dp))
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
                        color = c.surfaceAlt,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, c.border),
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
                                    tint = c.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (post.isFreePurchase) {
                                        "隐藏资源 · 0 国库券"
                                    } else if (post.payHint.isNotEmpty()) {
                                        "隐藏资源 · 售价 ${post.payHint}"
                                    } else {
                                        "购买后可查看资源链接"
                                    },
                                    color = c.textPrimary,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            val buyInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = { onBuyClick(post) },
                                enabled = !isPurchasing,
                                interactionSource = buyInteraction,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.action,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .pressScale(buyInteraction, 0.975f)
                            ) {
                                if (isPurchasing) {
                                    CircularProgressIndicator(
                                        color = c.action,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("正在解锁…")
                                } else {
                                    Text(
                                        text = if (post.isFreePurchase) "免费解锁" else "购买并解锁",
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
}

@Composable
private fun ResourceVaultSection(
    links: List<ResourceLink>,
    onCopy: (label: String, text: String) -> Unit,
    onOpen: (ResourceLink) -> Unit
) {
    val c = MoeTheme.colors
    Surface(
        color = c.surfaceAlt,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, c.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.heightIn(min = 32.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDownload,
                    contentDescription = null,
                    tint = c.action,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = "资源链接 · ${links.size}",
                    color = c.textPrimary,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                val shareableLinks = links.filter { !it.isForumAttachment }
                if (shareableLinks.size > 1) {
                    TextButton(
                        onClick = {
                            val allText = shareableLinks.joinToString("\n") { res ->
                                "${res.label}: ${res.copyText()}"
                            }
                            onCopy("全部 ${shareableLinks.size} 个链接", allText)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("复制全部", color = c.action, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            for (res in links) {
                HorizontalDivider(color = c.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (res.isForumAttachment) Icons.Rounded.Download else Icons.Rounded.Link,
                        contentDescription = null,
                        tint = c.textSecondary,
                        modifier = Modifier.size(17.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(res.label, color = c.textPrimary, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = res.url,
                            color = c.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!res.isForumAttachment) {
                        IconButton(
                            onClick = { onCopy("${res.label}链接", res.copyText()) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "复制${res.label}链接",
                                tint = c.action,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    val openInteraction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = { onOpen(res) },
                        interactionSource = openInteraction,
                        color = c.actionSoft,
                        contentColor = c.action,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.pressScale(openInteraction, 0.94f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("打开", style = MaterialTheme.typography.labelMedium)
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                if (res.code.isNotEmpty()) ResourceCodeRow("提取码", res.code, onCopy)
                if (res.extractPassword.isNotEmpty()) ResourceCodeRow("解压密码", res.extractPassword, onCopy)
            }
        }
    }
}

private fun ResourceLink.copyText() = buildString {
    append(url)
    if (code.isNotEmpty()) append(" 提取码: $code")
    if (extractPassword.isNotEmpty()) append(" 解压密码: $extractPassword")
}

@Composable
private fun ResourceCodeRow(label: String, value: String, onCopy: (String, String) -> Unit) {
    val c = MoeTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = { onCopy(label, value) },
        interactionSource = interaction,
        color = c.surface,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, 0.985f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(label, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            Text(value, color = c.textPrimary, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ContentCopy, "复制$label", tint = c.action, modifier = Modifier.size(16.dp))
        }
    }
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
