package io.github.mangi.eta.gateway

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * 内嵌 All In 网关的启动入口。
 *
 * All In 1.3.1-test (Build 264) 的代码已合入 Eta 本体，入口 Activity 不挂
 * LAUNCHER。这里用显式 ComponentName 拉起同进程面板，不依赖包可见性，也不读写
 * 其他应用的数据。
 */
object EmbeddedGateway {
    private const val PANEL_ACTIVITY = "com.gaeul.allin.MainActivity"

    fun openPanel(context: Context): Boolean {
        val intent = Intent().setComponent(ComponentName(context.packageName, PANEL_ACTIVITY))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return runCatching { context.startActivity(intent) }
            .onFailure {
                Toast.makeText(
                    context.applicationContext,
                    "All In 面板启动失败：${it.message.orEmpty()}",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            .isSuccess
    }
}
