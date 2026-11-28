package cc.moeshare.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import cc.moeshare.app.MoeApp
import cc.moeshare.app.R
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private var currentTabId: Int = R.id.nav_boards

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)
        ResponsiveUtils.setupEdgeToEdge(this, b.headerContent, b.bottomNav)

        updateSessionBadge()
        MoeApp.instance.session.onSessionChanged = {
            runOnUiThread { updateSessionBadge() }
        }

        b.btnOpenWeb.setOnClickListener {
            WebBrowserActivity.open(this, MoeParser.BASE_URL, "萌享网页版")
        }

        b.tvSessionBadge.setOnClickListener {
            b.bottomNav.selectedItemId = R.id.nav_profile
        }

        b.bottomNav.setOnItemSelectedListener { item ->
            currentTabId = item.itemId
            switchTab(item.itemId)
            true
        }
        b.bottomNav.setOnItemReselectedListener { }

        val targetTab = savedInstanceState?.getInt("current_tab_id", R.id.nav_boards) ?: R.id.nav_boards
        currentTabId = targetTab
        switchTab(targetTab)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt("current_tab_id", currentTabId)
    }

    override fun onResume() {
        super.onResume()
        updateSessionBadge()
    }

    fun updateSessionBadge(username: String? = null) {
        val loggedIn = MoeApp.instance.session.hasLoginCookie() || !username.isNullOrEmpty()
        if (loggedIn) {
            b.tvSessionBadge.text = username?.takeIf { it.isNotEmpty() } ?: "已登录"
            b.tvSessionBadge.setBackgroundResource(R.drawable.bg_badge_orange)
            b.tvSessionBadge.setTextColor(getColor(R.color.moe_accent_orange))
        } else {
            b.tvSessionBadge.text = "访客模式"
            b.tvSessionBadge.setBackgroundResource(R.drawable.bg_pill_glass)
            b.tvSessionBadge.setTextColor(getColor(R.color.moe_header_fg_muted))
        }
    }

    private fun switchTab(itemId: Int) {
        val tag = "tab_$itemId"
        val fm = supportFragmentManager
        val tx = fm.beginTransaction()
        for (frag in fm.fragments) {
            tx.hide(frag)
        }
        var target: Fragment? = fm.findFragmentByTag(tag)
        if (target == null) {
            target = when (itemId) {
                R.id.nav_boards -> BoardsFragment()
                R.id.nav_feed -> FeedFragment()
                R.id.nav_search -> SearchFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> BoardsFragment()
            }
            tx.add(R.id.fragmentContainer, target, tag)
        } else {
            tx.show(target)
        }
        tx.commitAllowingStateLoss()
    }

    fun openWebLogin() {
        startActivity(
            Intent(this, WebBrowserActivity::class.java)
                .putExtra(WebBrowserActivity.EXTRA_URL, "https://moeshare.cc/login.php")
                .putExtra(WebBrowserActivity.EXTRA_TITLE, "登录 / 过盾验证")
        )
    }
}
