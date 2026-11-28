package cc.moeshare.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import cc.moeshare.app.MoeApp
import cc.moeshare.app.R
import cc.moeshare.app.data.MoeParser
import cc.moeshare.app.databinding.DialogImportCookieBinding
import cc.moeshare.app.databinding.FragmentProfileBinding
import coil.load
import coil.transform.CircleCropTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileFragment : Fragment() {

    private var _b: FragmentProfileBinding? = null
    private val b get() = _b!!

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _b = FragmentProfileBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val basePad = resources.getDimensionPixelSize(R.dimen.page_padding)
        ResponsiveUtils.applyReadableWidthPadding(b.scrollProfile, basePad)

        b.btnWebLogin.setOnClickListener {
            (activity as? MainActivity)?.openWebLogin()
        }

        b.btnDailyCheckIn.setOnClickListener {
            WebBrowserActivity.open(requireContext(), "https://moeshare.cc/u.php", "每日打卡 / 个人空间")
        }

        b.btnImportCookie.setOnClickListener { showImportCookieDialog() }

        b.btnToggleTheme.setOnClickListener {
            val session = MoeApp.instance.session
            val next = !session.isDarkMode()
            session.setDarkMode(next)
            AppCompatDelegate.setDefaultNightMode(
                if (next) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        b.btnLogout.setOnClickListener {
            MoeApp.instance.session.clearSession()
            cc.moeshare.app.data.ThreadPreviewCache.clearAll()
            Toast.makeText(requireContext(), "已清除本地登录 Cookie", Toast.LENGTH_SHORT).show()
            refreshProfile()
        }

        refreshProfile()
    }

    override fun onResume() {
        super.onResume()
        refreshProfile()
    }

    private fun refreshProfile() {
        val binding = _b ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml("https://moeshare.cc/u.php")
            if (_b == null) return@launch
            if (res.html.isEmpty()) return@launch

            val profile = withContext(Dispatchers.Default) { MoeParser.parseUserProfile(res.html) }
            if (profile.isLoggedIn) {
                binding.tvUsername.text = profile.username
                binding.tvUserMeta.text = buildString {
                    append("UID: ${profile.uid}")
                    if (profile.userGroup.isNotEmpty()) append(" · ${profile.userGroup}")
                }
                binding.tvMb.text = profile.mb
                binding.tvMd.text = profile.md
                binding.tvTreasury.text = profile.treasury
                binding.tvCheckIn.text = profile.checkInDays
                if (profile.avatarUrl.isNotEmpty()) {
                    binding.ivAvatar.load(profile.avatarUrl) {
                        placeholder(R.mipmap.ic_launcher_round)
                        error(R.mipmap.ic_launcher_round)
                        transformations(CircleCropTransformation())
                    }
                }
                (activity as? MainActivity)?.updateSessionBadge(profile.username)
            } else {
                binding.tvUsername.text = "未登录访客"
                binding.tvUserMeta.text = "登录或导入 Cookie 解锁全部漫画版块"
                binding.tvMb.text = "-"
                binding.tvMd.text = "-"
                binding.tvTreasury.text = "-"
                binding.tvCheckIn.text = "-"
                binding.ivAvatar.setImageResource(R.mipmap.ic_launcher_round)
                (activity as? MainActivity)?.updateSessionBadge(null)
            }
        }
    }

    private fun showImportCookieDialog() {
        val dialogBinding = DialogImportCookieBinding.inflate(layoutInflater)
        dialogBinding.etCookie.setText(MoeApp.instance.session.getSavedCookieRaw())

        AlertDialog.Builder(requireContext())
            .setTitle("导入 Cookie")
            .setView(dialogBinding.root)
            .setPositiveButton("保存并应用") { _, _ ->
                val ck = dialogBinding.etCookie.text.toString().trim()
                val ua = dialogBinding.etUserAgent.text.toString().trim()
                if (ck.isNotEmpty()) {
                    cc.moeshare.app.data.ThreadPreviewCache.clearAll()
                    MoeApp.instance.session.importCookieString(ck, ua.ifEmpty { null })
                    Toast.makeText(requireContext(), "Cookie 已导入，正在刷新...", Toast.LENGTH_SHORT).show()
                    refreshProfile()
                }
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _b = null
    }
}
