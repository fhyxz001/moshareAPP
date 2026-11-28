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
import cc.moeshare.app.data.ThreadPreviewCache
import cc.moeshare.app.databinding.DialogBangumiSettingsBinding
import cc.moeshare.app.databinding.DialogImportCookieBinding
import cc.moeshare.app.databinding.FragmentProfileBinding
import cc.moeshare.app.net.BangumiClient
import coil.load
import coil.transform.CircleCropTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ProfileFragment : Fragment() {

    private var _b: FragmentProfileBinding? = null
    private val b get() = _b!!
    private var refreshJob: Job? = null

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

        b.btnBangumiSettings.setOnClickListener { showBangumiSettingsDialog() }
        updateBangumiButtonSummary()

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
        val hasCookie = MoeApp.instance.session.hasLoginCookie()
        if (hasCookie && binding.tvUsername.text == "未登录访客") {
            binding.tvUserMeta.text = "正在同步个人资料..."
        } else if (!hasCookie) {
            renderGuest(binding)
            return
        }

        refreshJob?.cancel()
        refreshJob = viewLifecycleOwner.lifecycleScope.launch {
            val res = MoeApp.instance.session.fetchHtml("https://moeshare.cc/u.php")
            if (_b == null) return@launch
            if (res.needsChallenge) {
                binding.tvUserMeta.text = "触发安全验证，请重新通过网页验证后同步"
                return@launch
            }
            if (res.html.isEmpty()) {
                if (hasCookie && binding.tvUsername.text == "未登录访客") {
                    binding.tvUserMeta.text = res.error ?: "同步失败，请稍后重试"
                }
                return@launch
            }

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
                renderGuest(binding)
            }
        }
    }

    private fun renderGuest(binding: FragmentProfileBinding) {
        binding.tvUsername.text = "未登录访客"
        binding.tvUserMeta.text = "登录或导入 Cookie 解锁全部漫画版块"
        binding.tvMb.text = "-"
        binding.tvMd.text = "-"
        binding.tvTreasury.text = "-"
        binding.tvCheckIn.text = "-"
        binding.ivAvatar.setImageResource(R.mipmap.ic_launcher_round)
        (activity as? MainActivity)?.updateSessionBadge(null)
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

    private fun updateBangumiButtonSummary() {
        val binding = _b ?: return
        val session = MoeApp.instance.session
        binding.btnBangumiSettings.text = if (session.isBangumiCoverEnabled()) {
            val host = session.getBangumiApiBase().removePrefix("https://").removePrefix("http://")
            "Bangumi 封面 API（$host）"
        } else {
            "Bangumi 封面 API（已关闭 · 原帖抓取）"
        }
    }

    private fun showBangumiSettingsDialog() {
        val session = MoeApp.instance.session
        val dialogBinding = DialogBangumiSettingsBinding.inflate(layoutInflater)
        dialogBinding.switchBangumiEnabled.isChecked = session.isBangumiCoverEnabled()
        dialogBinding.etBangumiApiBase.setText(session.getBangumiApiBase())
        dialogBinding.etBangumiToken.setText(session.getBangumiToken())

        AlertDialog.Builder(requireContext())
            .setTitle("Bangumi 封面接口设置")
            .setView(dialogBinding.root)
            .setPositiveButton("保存并应用") { _, _ ->
                val enabled = dialogBinding.switchBangumiEnabled.isChecked
                val apiBase = dialogBinding.etBangumiApiBase.text.toString().trim()
                    .ifEmpty { BangumiClient.DEFAULT_API_BASE }
                val token = dialogBinding.etBangumiToken.text.toString().trim()
                session.saveBangumiSettings(enabled, apiBase, token)
                ThreadPreviewCache.clearImagesOnly()
                updateBangumiButtonSummary()
                Toast.makeText(requireContext(), "Bangumi API 设置已保存", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("恢复默认") { _, _ ->
                session.saveBangumiSettings(true, BangumiClient.DEFAULT_API_BASE, "")
                ThreadPreviewCache.clearImagesOnly()
                updateBangumiButtonSummary()
                Toast.makeText(requireContext(), "已恢复默认 Bangumi API", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        refreshJob?.cancel()
        _b = null
    }
}
