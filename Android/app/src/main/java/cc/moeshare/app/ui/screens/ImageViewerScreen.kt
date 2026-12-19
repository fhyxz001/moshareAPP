package cc.moeshare.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale
import coil.compose.SubcomposeAsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ImageViewerScreen(
    images: List<String>,
    initialIndex: Int,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val safeStart = initialIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeStart, pageCount = { images.size })
    var showChrome by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var dismissDragProgress by remember { mutableFloatStateOf(0f) }
    val bgAlpha by animateFloatAsState(
        targetValue = (1f - dismissDragProgress * 0.65f).coerceIn(0.32f, 1f),
        animationSpec = if (dismissDragProgress > 0f) snap() else tween(180),
        label = "viewer_bg_alpha"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = bgAlpha))
    ) {
        val widthClass = ScreenWidthClass.fromWidth(maxWidth)
        if (images.isNotEmpty()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                ZoomableImagePage(
                    imageUrl = images[page],
                    onSingleTap = { showChrome = !showChrome },
                    onDragProgressChanged = { p -> dismissDragProgress = p },
                    onDismiss = onClose
                )
            }
        }

        AnimatedVisibility(
            visible = showChrome && dismissDragProgress < 0.08f,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = widthClass.pagePadding, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val backInteraction = remember { MutableInteractionSource() }
                    Surface(
                        color = Color(0x88000000),
                        shape = CircleShape,
                        modifier = Modifier.pressScale(backInteraction, 0.9f)
                    ) {
                        IconButton(onClick = onClose, interactionSource = backInteraction) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "关闭",
                                tint = Color.White
                            )
                        }
                    }

                    if (images.size > 1) {
                        Surface(
                            color = Color(0x88000000),
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${images.size}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    val saveInteraction = remember { MutableInteractionSource() }
                    Surface(
                        color = Color(0x88000000),
                        shape = CircleShape,
                        modifier = Modifier.pressScale(saveInteraction, 0.9f)
                    ) {
                        IconButton(
                            enabled = !isSaving && images.isNotEmpty(),
                            interactionSource = saveInteraction,
                            onClick = {
                                val targetUrl = images.getOrNull(pagerState.currentPage) ?: return@IconButton
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("ImageUrl", targetUrl))
                                    Toast.makeText(
                                        ctx,
                                        "系统版本较低不支持直存相册，已复制图片链接",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    return@IconButton
                                }
                                isSaving = true
                                scope.launch {
                                    val ok = saveImageToGallery(ctx, targetUrl)
                                    isSaving = false
                                    Toast.makeText(
                                        ctx,
                                        if (ok) "已保存到相册 Pictures/MoeShare" else "保存失败，图片仍在加载或网络受限",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = "保存图片",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = widthClass.pagePadding, vertical = 16.dp)
                ) {
                    Surface(
                        color = Color(0x66000000),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = if (widthClass.isCompact) {
                                "双指缩放 · 双击 · 下拉关闭"
                            } else {
                                "双指捏合缩放 · 双击放大 · 左右滑动切图 · 下拉关闭"
                            },
                            color = Color(0xFFD1D5DB),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ZoomableImagePage(
    imageUrl: String,
    onSingleTap: () -> Unit,
    onDragProgressChanged: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    val viewConfig = LocalViewConfiguration.current
    var scale by remember(imageUrl) { mutableFloatStateOf(1f) }
    var isAnimating by remember(imageUrl) { mutableStateOf(false) }
    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = if (isAnimating) tween(220) else snap(),
        finishedListener = { isAnimating = false },
        label = "zoom_scale"
    )
    var offset by remember(imageUrl) { mutableStateOf(Offset.Zero) }
    var dragOffsetY by remember(imageUrl) { mutableFloatStateOf(0f) }
    var isDraggingDismiss by remember(imageUrl) { mutableStateOf(false) }
    val animatedDragY by animateFloatAsState(
        targetValue = dragOffsetY,
        animationSpec = if (isDraggingDismiss) snap() else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "drag_dismiss_y"
    )
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val dismissThreshold = 220f
    val dismissScale = (1f - (kotlin.math.abs(animatedDragY) / 1400f)).coerceIn(0.84f, 1f)

    fun clampOffset(raw: Offset, s: Float): Offset {
        if (s <= 1.01f) return Offset.Zero
        val maxX = ((containerSize.width * (s - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (s - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(imageUrl) {
                detectTapGestures(
                    onTap = { onSingleTap() },
                    onDoubleTap = {
                        isAnimating = true
                        if (scale > 1.2f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.4f
                        }
                    }
                )
            }
            .pointerInput(imageUrl) {
                val touchSlop = viewConfig.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var accumDx = 0f
                    var accumDy = 0f
                    var trackingVertical = false
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount > 1 || scale > 1.01f) {
                            isAnimating = false
                            trackingVertical = false
                            isDraggingDismiss = false
                            dragOffsetY = 0f
                            onDragProgressChanged(0f)
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val newScale = (scale * zoomChange).coerceIn(1f, 4.5f)
                            scale = newScale
                            offset = if (newScale <= 1.01f) {
                                Offset.Zero
                            } else {
                                clampOffset(offset + panChange, newScale)
                            }
                            event.changes.forEach { change ->
                                if (change.positionChanged()) change.consume()
                            }
                        } else if (pointerCount == 1) {
                            val panChange = event.calculatePan()
                            accumDx += panChange.x
                            accumDy += panChange.y
                            if (!trackingVertical &&
                                kotlin.math.abs(accumDy) > touchSlop &&
                                kotlin.math.abs(accumDy) > kotlin.math.abs(accumDx) * 1.15f
                            ) {
                                trackingVertical = true
                                isDraggingDismiss = true
                            }
                            if (trackingVertical) {
                                dragOffsetY += panChange.y
                                onDragProgressChanged(
                                    (kotlin.math.abs(dragOffsetY) / dismissThreshold).coerceIn(0f, 1f)
                                )
                                event.changes.forEach { change ->
                                    if (change.positionChanged()) change.consume()
                                }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (isDraggingDismiss) {
                        val finalDrag = dragOffsetY
                        isDraggingDismiss = false
                        onDragProgressChanged(0f)
                        if (kotlin.math.abs(finalDrag) >= dismissThreshold) {
                            onDismiss()
                        } else {
                            dragOffsetY = 0f
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        SubcomposeAsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            loading = {
                CircularProgressIndicator(color = Color.White)
            },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedScale * dismissScale
                    scaleY = animatedScale * dismissScale
                    translationX = offset.x
                    translationY = offset.y + animatedDragY
                }
        )
    }
}

private suspend fun saveImageToGallery(context: Context, imageUrl: String): Boolean =
    withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        val resolver = context.contentResolver
        var insertedUri: android.net.Uri? = null
        try {
            val req = ImageRequest.Builder(context)
                .data(imageUrl)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(req) as? SuccessResult ?: return@withContext false
            val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@withContext false

            val filename = "moeshare_${System.currentTimeMillis()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, filename)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MoeShare")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext false
            insertedUri = uri
            resolver.openOutputStream(uri)?.use { out ->
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)) { "Compress failed" }
            } ?: error("Cannot open output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Throwable) {
            insertedUri?.let { runCatching { resolver.delete(it, null, null) } }
            false
        }
    }
