package cc.moeshare.app.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import cc.moeshare.app.MoeApp
import cc.moeshare.app.data.ThreadPreviewCache
import cc.moeshare.app.databinding.ActivityWebBrowserBinding

class WebBrowserActivity : AppCompatActivity() {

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

    private lateinit var b: ActivityWebBrowserBinding

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityWebBrowserBinding.inflate(layoutInflater)
        setContentView(b.root)
        ResponsiveUtils.setupEdgeToEdge(this, b.topHeader, b.webView)

        val startUrl = intent.getStringExtra(EXTRA_URL) ?: "https://moeshare.cc/"
        val initTitle = intent.getStringExtra(EXTRA_TITLE) ?: "萌享网页"
        b.tvWebTitle.text = initTitle

        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(b.webView, true)

        b.webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            builtInZoomControls = true
            displayZoomControls = false
            userAgentString = MoeApp.instance.session.getEffectiveUserAgent()
        }

        b.webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                b.progressBar.progress = newProgress
                b.progressBar.visibility = if (newProgress >= 100) View.GONE else View.VISIBLE
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) b.tvWebTitle.text = title
            }
        }

        b.webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                b.progressBar.visibility = View.VISIBLE
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                CookieManager.getInstance().flush()
                val ck = CookieManager.getInstance().getCookie("https://moeshare.cc").orEmpty()
                if (url?.contains("login.php") == false && ck.contains("8017a_winduser=")) {
                    MoeApp.instance.session.reloadOriginAnchor()
                    MoeApp.instance.session.onSessionChanged?.invoke()
                }
            }
        }

        b.btnClose.setOnClickListener { syncAndFinish() }
        b.btnDoneSync.setOnClickListener {
            Toast.makeText(this, "已同步 Cookie 与会话状态", Toast.LENGTH_SHORT).show()
            syncAndFinish()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (b.webView.canGoBack()) {
                    b.webView.goBack()
                } else {
                    syncAndFinish()
                }
            }
        })

        b.webView.loadUrl(startUrl)
    }

    private fun syncAndFinish() {
        CookieManager.getInstance().flush()
        ThreadPreviewCache.clearAll()
        MoeApp.instance.session.reloadOriginAnchor()
        MoeApp.instance.session.onSessionChanged?.invoke()
        finish()
    }
}
