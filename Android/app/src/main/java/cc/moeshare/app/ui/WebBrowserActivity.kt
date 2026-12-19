package cc.moeshare.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import cc.moeshare.app.MoeApp
import cc.moeshare.app.ui.theme.MoeShareTheme
import cc.moeshare.app.ui.theme.MoeTheme
import cc.moeshare.app.ui.theme.ScreenWidthClass
import cc.moeshare.app.ui.theme.pressScale

class WebBrowserActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URL = "extra_url"
        const val EXTRA_TITLE = "extra_title"

        fun open(ctx: Context, url: String, title: String = "萌享网页") {
            ctx.startActivity(
                Intent(ctx, WebBrowserActivity::class.java)
                    .putExtra(EXTRA_URL, url)
                    .putExtra(EXTRA_TITLE, title)
            )
        }
    }

    private var webViewRef: WebView? = null
    private var pageTitle by mutableStateOf("萌享网页")
    private var currentUrl by mutableStateOf("")
    private var loadProgress by mutableIntStateOf(0)
    private var lastSyncedClearance by mutableStateOf("")

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val startUrl = intent.getStringExtra(EXTRA_URL) ?: "https://moeshare.cc/"
        pageTitle = intent.getStringExtra(EXTRA_TITLE) ?: "萌享网页"
        currentUrl = startUrl

        val container = (application as MoeApp).container

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val wv = webViewRef
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                } else {
                    syncAndFinish()
                }
            }
        })

        setContent {
            val appSettings by container.prefs.settings.collectAsState()
            MoeShareTheme(themeMode = appSettings.themeMode) {
                val c = MoeTheme.colors
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(c.bg)
                        .navigationBarsPadding()
                ) {
                    Surface(color = c.header) {
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val isCompact = ScreenWidthClass.fromWidth(maxWidth).isCompact
                            Column {
                                Row(
                                    modifier = Modifier
                                        .statusBarsPadding()
                                        .fillMaxWidth()
                                        .padding(horizontal = if (isCompact) 2.dp else 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = { syncAndFinish() }) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = "关闭",
                                            tint = c.textPrimary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pageTitle,
                                            color = c.textPrimary,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (currentUrl.isNotEmpty()) {
                                            Text(
                                                text = currentUrl,
                                                color = c.textMuted,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Normal),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(if (isCompact) 4.dp else 8.dp))
                                    val syncInteraction = remember { MutableInteractionSource() }
                                    Button(
                                        onClick = {
                                            Toast.makeText(
                                                this@WebBrowserActivity,
                                                "已同步 Cookie 与会话状态",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            syncAndFinish()
                                        },
                                        interactionSource = syncInteraction,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = c.action,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(
                                            horizontal = if (isCompact) 10.dp else 12.dp,
                                            vertical = 6.dp
                                        ),
                                        modifier = Modifier.pressScale(syncInteraction, 0.94f)
                                    ) {
                                        Text(
                                            text = if (isCompact) "同步" else "完成并同步",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (loadProgress in 1..99) {
                                    LinearProgressIndicator(
                                        progress = { loadProgress / 100f },
                                        color = c.action,
                                        trackColor = c.actionSoft,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else {
                                    HorizontalDivider(color = c.border)
                                }
                            }
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                val cm = CookieManager.getInstance()
                                cm.setAcceptCookie(true)
                                cm.setAcceptThirdPartyCookies(this, true)

                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    useWideViewPort = true
                                    loadWithOverviewMode = true
                                    builtInZoomControls = true
                                    displayZoomControls = false
                                    userAgentString = container.session.getEffectiveUserAgent()
                                }

                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        loadProgress = newProgress
                                    }

                                    override fun onReceivedTitle(view: WebView?, title: String?) {
                                        if (!title.isNullOrBlank()) pageTitle = title
                                    }
                                }

                                webViewClient = object : WebViewClient() {
                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean = false

                                    override fun onPageStarted(
                                        view: WebView?,
                                        url: String?,
                                        favicon: Bitmap?
                                    ) {
                                        if (!url.isNullOrEmpty()) currentUrl = url
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        if (!url.isNullOrEmpty()) currentUrl = url
                                        CookieManager.getInstance().flush()
                                        val ck = CookieManager.getInstance()
                                            .getCookie("https://moeshare.cc")
                                            .orEmpty()
                                        val clearance = Regex("""cf_clearance=([^;]+)""")
                                            .find(ck)?.groupValues?.getOrNull(1).orEmpty()
                                        val clearanceUpdated = clearance.isNotEmpty() && clearance != lastSyncedClearance
                                        if (clearanceUpdated) {
                                            lastSyncedClearance = clearance
                                        }
                                        if ((url?.contains("login.php") == false && ck.contains("8017a_winduser=")) || clearanceUpdated) {
                                            container.session.notifySessionChanged()
                                        }
                                    }
                                }

                                webViewRef = this
                                loadUrl(startUrl)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        webViewRef?.apply {
            stopLoading()
            destroy()
        }
        webViewRef = null
        super.onDestroy()
    }

    private fun syncAndFinish() {
        CookieManager.getInstance().flush()
        val container = (application as MoeApp).container
        container.repository.clearAllCache()
        container.session.syncSessionAfterWebLogin()
        finish()
    }
}
