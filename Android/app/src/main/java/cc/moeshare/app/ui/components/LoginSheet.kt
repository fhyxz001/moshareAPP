package cc.moeshare.app.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cc.moeshare.app.AppContainer
import cc.moeshare.app.data.RepoResult
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.pressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

private const val LOGIN_URL = "https://moeshare.cc/login.php"

// Scope layout changes to the full official form, never read or submit its fields.
private val mobileLayout = """
    (() => {
      if (location.protocol !== 'https:' || !['moeshare.cc','www.moeshare.cc'].includes(location.hostname)
          || location.pathname !== '/login.php' || document.getElementById('moe-layout')) return;
      const form = Array.from(document.forms).find(f => !f.closest('#banner') && f.querySelector('input[type=password]'));
      if (!form) return;
      const viewport = document.querySelector('meta[name=viewport]') || document.createElement('meta');
      viewport.name = 'viewport'; viewport.content = 'width=device-width, initial-scale=1';
      document.head.append(viewport);
      for (let el=form; el && el!==document.body; el=el.parentElement) {
        el.classList.add('moe-path');
      }
      const style = document.createElement('style'); style.id = 'moe-layout';
      style.textContent = `
        body,html { margin:0!important; min-width:0!important; background:#fffefa!important; }
        body > :not(.moe-path), .moe-path:not(form) > :not(.moe-path) { display:none!important; }
        .moe-path, form.moe-path table { width:100%!important; min-width:0!important; max-width:100%!important;
          margin:0!important; padding:0!important; border:0!important; float:none!important; box-sizing:border-box; }
        form.moe-path { display:block!important; padding:12px 0 32px!important; }
        form.moe-path :is(dl,dt,dd,div,p,fieldset,section,li,ul) {
          float:none!important; position:static!important; clear:both!important; box-sizing:border-box!important;
          width:100%!important; max-width:100%!important; min-width:0!important; height:auto!important;
          text-align:left!important; margin:0!important; padding:0!important; overflow:visible!important;
        }
        form.moe-path :is(dt,dd) { display:block!important; font:14px/1.6 sans-serif!important; color:#344054!important; }
        form.moe-path dt { margin:14px 0 5px!important; font-weight:600!important; }
        form.moe-path :is(input,select,button,img,span,label,a) { float:none!important; max-width:100%!important; box-sizing:border-box!important; }
        form.moe-path :is(input[type=radio],input[type=checkbox]) { accent-color:#344054; margin:6px!important; }
        form.moe-path :is(table,tbody,tr,th,td) { display:block!important; width:auto!important; height:auto!important;
          text-align:left!important; background:transparent!important; border:none!important; padding:0!important; }
        form.moe-path tr[style*='display: none'], form.moe-path tr[style*='display:none'] { display:none!important; }
        form.moe-path :is(td,th,p,div,label) { color:#344054!important; font:14px/1.65 sans-serif!important; white-space:normal!important; }
        form.moe-path th { margin:14px 0 6px!important; font-weight:600!important; }
        form.moe-path :is(input:not([type]),input[type=text],input[type=password],select) {
          width:100%!important; height:46px!important; padding:8px 12px!important; margin:5px 0!important;
          border:1px solid #d9dee5!important; background:#f8f9fb!important; border-radius:9px!important;
          box-sizing:border-box; font:16px sans-serif!important; color:#344054!important; }
        form.moe-path :is(input,select):focus { outline:2px solid #536b82; }
        form.moe-path :is(button,input[type=submit]) { width:100%!important; height:46px!important; padding:0 28px!important;
          border-radius:10px!important; background:#344054!important; color:white!important; border:0!important; font:600 16px sans-serif!important; }
        form.moe-path :is(.btn,.btn span,.bt,.bt span,.btn2,.btn2 span) { background:none!important; padding:0!important; display:block!important; width:100%!important; height:auto!important; }
        form.moe-path img { max-width:100%; } form.moe-path a { color:#39656a!important; }
      `;
      document.head.append(style);
      window.scrollTo(0,0);
    })();
""".trimIndent()

private fun Uri.isForumPage() = scheme == "https" && (port == -1 || port == 443) &&
    (host == "moeshare.cc" || host == "www.moeshare.cc")

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun LoginSheet(container: AppContainer, onDismiss: () -> Unit) {
    val c = MoeTheme.colors
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var checking by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var page by remember { mutableIntStateOf(0) }
    var lastLoadedPath by remember { mutableStateOf("") }
    val initialCookie = remember { container.session.getCurrentCookies() }
    val existingSession = remember { container.session.hasLoginCookie() }

    // A completed navigation alone is not proof of sign-in (e.g. a challenge or rejected form).
    // Only auto-dismiss on newly acquired login or freshly updated cookies/challenge clearance.
    LaunchedEffect(page, loading, failure) {
        if (loading || failure != null || page == 0) return@LaunchedEffect
        while (true) {
            val currentCookie = container.session.getCurrentCookies()
            val hasLogin = currentCookie.contains("8017a_winduser=")
            val sessionChanged = currentCookie != initialCookie
            val movedPastLogin = lastLoadedPath.isNotEmpty() && lastLoadedPath != "/login.php"
            if ((!existingSession && hasLogin) || (existingSession && sessionChanged && movedPastLogin)) {
                break
            }
            if (existingSession && sessionChanged && hasLogin) {
                break
            }
            delay(1000)
        }
        repeat(2) { attempt ->
            if (attempt > 0) delay(3000)
            if (container.session.hasLoginCookie()) {
                checking = true
                val result = try {
                    withTimeoutOrNull(12_000) { container.repository.loadUserProfile() }
                } finally {
                    checking = false
                }
                if (result is RepoResult.Success && result.data.isLoggedIn) {
                    container.repository.clearAllCache()
                    container.session.syncSessionAfterWebLogin()
                    onDismiss()
                    return@LaunchedEffect
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            val isCompact = maxWidth < 360.dp
            val isShortHeight = maxHeight < 520.dp
            Surface(
                modifier = Modifier
                    .padding(horizontal = if (isCompact || isShortHeight) 6.dp else 12.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .fillMaxHeight(if (isShortHeight) 0.96f else 0.92f),
                color = c.header,
                shape = RoundedCornerShape(if (isCompact) 14.dp else 18.dp)
            ) {
                Column(Modifier.fillMaxSize().imePadding()) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(
                                start = if (isCompact) 12.dp else 18.dp,
                                end = 6.dp,
                                top = if (isShortHeight) 8.dp else 12.dp,
                                bottom = if (isShortHeight) 8.dp else 12.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MoeBrandMark(size = if (isCompact || isShortHeight) 32.dp else 38.dp)
                        Spacer(Modifier.width(if (isCompact) 8.dp else 12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = if (existingSession) "登录与验证" else "登录萌享",
                                style = if (isCompact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            AnimatedContent(
                                targetState = checking,
                                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(120)) },
                                label = "login_subtitle"
                            ) { isChecking ->
                                Text(
                                    text = if (isChecking) "正在确认登录状态…" else "moeshare.cc · 登录后自动返回",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val refreshInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = { failure = null; loading = true; retry++ },
                            interactionSource = refreshInteraction,
                            modifier = Modifier.pressScale(refreshInteraction, 0.9f)
                        ) {
                            Icon(Icons.Rounded.Refresh, "重新加载登录页", tint = c.textSecondary)
                        }
                        val closeInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onDismiss,
                            interactionSource = closeInteraction,
                            modifier = Modifier.pressScale(closeInteraction, 0.9f)
                        ) {
                            Icon(Icons.Rounded.Close, "关闭登录", tint = c.action)
                        }
                    }
                    if ((loading || checking) && failure == null) {
                        LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = c.accent, trackColor = c.border)
                    } else HorizontalDivider(thickness = 2.dp, color = c.border)

                    key(retry) {
                        val error = failure
                        if (error != null) {
                            Column(
                                Modifier.fillMaxSize().padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(error, color = c.textSecondary, style = MaterialTheme.typography.bodyMedium)
                                Spacer(Modifier.height(16.dp))
                                Button(onClick = { failure = null; loading = true; retry++ }) { Text("重新加载") }
                            }
                        } else {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = if (isCompact) 6.dp else 14.dp),
                                factory = { context ->
                                    WebView(context).apply {
                                        settings.apply {
                                            useWideViewPort = true
                                            loadWithOverviewMode = true
                                            javaScriptEnabled = true
                                            domStorageEnabled = true
                                            allowFileAccess = false
                                            allowContentAccess = false
                                            builtInZoomControls = true
                                            displayZoomControls = false
                                            userAgentString = container.session.getEffectiveUserAgent()
                                        }
                                        webViewClient = object : WebViewClient() {
                                            private var redirected = false
                                            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                                                request.isForMainFrame && !request.url.isForumPage()

                                            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                                                if (!Uri.parse(url).isForumPage()) {
                                                    view.stopLoading()
                                                    failure = "请在萌享官方站点完成登录"
                                                }
                                                loading = true
                                            }

                                            override fun onPageFinished(view: WebView, url: String) {
                                                CookieManager.getInstance().flush()
                                                if (view.url == url && Uri.parse(url).isForumPage()) {
                                                    val path = Uri.parse(url).path.orEmpty()
                                                    lastLoadedPath = path
                                                    if (path.startsWith("/simple") && !container.session.hasLoginCookie()) {
                                                        if (!redirected) {
                                                            redirected = true
                                                            view.loadUrl(LOGIN_URL, mapOf("Referer" to "https://moeshare.cc/simple/"))
                                                        } else {
                                                            failure = "站点返回了简版目录，暂时无法显示登录表单。"
                                                        }
                                                        return
                                                    }
                                                    if (path == "/login.php") view.evaluateJavascript(mobileLayout, null)
                                                    loading = false
                                                    page++
                                                }
                                            }

                                            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                                if (request.isForMainFrame) failure = "登录页加载失败，请检查网络连接"
                                            }
                                        }
                                        loadUrl(LOGIN_URL)
                                    }
                                },
                                onRelease = {
                                    it.webViewClient = WebViewClient()
                                    it.stopLoading()
                                    it.destroy()
                                },
                                update = {}
                            )
                        }
                    }
                }
            }
        }
    }
}
