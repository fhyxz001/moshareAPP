package cc.moeshare.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import cc.moeshare.app.MoeApp
import cc.moeshare.app.ui.theme.MoeShareTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as MoeApp).container
        setContent {
            val settings by container.prefs.settings.collectAsState()
            val navVm: MoeNavViewModel = viewModel()
            val topRoute = navVm.backStack.lastOrNull()?.route

            MoeShareTheme(
                themeMode = settings.themeMode,
                forceDarkSystemBars = topRoute is MoeRoute.ImageViewer
            ) {
                MoeAppShell(
                    container = container,
                    navVm = navVm,
                    onOpenWeb = { url, title ->
                        WebBrowserActivity.open(this, url, title)
                    },
                    onOpenLogin = {
                        WebBrowserActivity.open(
                            this,
                            "https://moeshare.cc/login.php",
                            "登录 / 安全验证"
                        )
                    }
                )
            }
        }
    }
}
