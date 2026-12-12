package cc.moeshare.app.ui.components

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cc.moeshare.app.net.BangumiClient
import cc.moeshare.app.ui.theme.MoeTheme

@Composable
fun ImportCookieDialog(
    initialCookie: String,
    initialUserAgent: String,
    onDismiss: () -> Unit,
    onConfirm: (cookie: String, userAgent: String) -> Unit
) {
    val c = MoeTheme.colors
    val ctx = LocalContext.current
    var cookie by remember { mutableStateOf(initialCookie) }
    var ua by remember { mutableStateOf(initialUserAgent) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导入浏览器 Cookie", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "粘贴从浏览器复制的 Cookie（需包含 8017a_winduser，若过盾请包含 cf_clearance）：",
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = cookie,
                    onValueChange = { cookie = it },
                    label = { Text("Cookie") },
                    placeholder = { Text("8017a_winduser=...; cf_clearance=...") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = cm.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                            if (clip.isNotBlank()) cookie = clip
                        }
                    ) {
                        Text("从剪贴板粘贴")
                    }
                }
                OutlinedTextField(
                    value = ua,
                    onValueChange = { ua = it },
                    label = { Text("User-Agent（可选）") },
                    placeholder = { Text("留空则使用系统默认 UA") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(cookie, ua) },
                colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("保存并应用")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

@Composable
fun BangumiSettingsDialog(
    initialEnabled: Boolean,
    initialApiBase: String,
    initialToken: String,
    onDismiss: () -> Unit,
    onResetDefault: () -> Unit,
    onSave: (enabled: Boolean, apiBase: String, token: String) -> Unit
) {
    val c = MoeTheme.colors
    var enabled by remember { mutableStateOf(initialEnabled) }
    var apiBase by remember { mutableStateOf(initialApiBase) }
    var token by remember { mutableStateOf(initialToken) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bangumi 封面接口设置", style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "启用 Bangumi 海报匹配",
                            color = c.textPrimary,
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "关闭后将改为抓取原帖首楼图片作为封面",
                            color = c.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }

                OutlinedTextField(
                    value = apiBase,
                    onValueChange = { apiBase = it },
                    label = { Text("API 地址（支持自定义反代）") },
                    placeholder = { Text(BangumiClient.DEFAULT_API_BASE) },
                    singleLine = true,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text("Access Token（可选）") },
                    placeholder = { Text("留空则匿名访问公共接口") },
                    singleLine = true,
                    enabled = enabled,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = onResetDefault,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("恢复默认 (${BangumiClient.DEFAULT_API_BASE})")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(enabled, apiBase, token) },
                colors = ButtonDefaults.buttonColors(containerColor = c.action, contentColor = MaterialTheme.colorScheme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("保存并应用")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
