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
    private const val GATEWAY_SERVICE = "com.gaeul.allin.GatewayService"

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

    /**
     * 随 Eta 进程启动网关。
     *
     * 网关与 Eta 同进程、同生命周期：Eta 起来网关就起来，Eta 被杀网关跟着停，
     * 不依赖任何闹钟/Job/root 保活。
     */
    fun startGateway(context: Context): Boolean {
        val app = context.applicationContext
        if (!isGatewayEnabled(app)) return false
        val intent = Intent().setComponent(ComponentName(app.packageName, GATEWAY_SERVICE))
        return runCatching {
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                app.startForegroundService(intent)
            } else {
                app.startService(intent)
            }
            true
        }.onFailure {
            android.util.Log.w("EmbeddedGateway", "start gateway failed", it)
        }.getOrDefault(false)
    }

    /** 读取面板里的网关总开关，默认开启。 */
    private fun isGatewayEnabled(context: Context): Boolean = runCatching {
        context.getSharedPreferences("magpie_prefs", Context.MODE_PRIVATE)
            .getBoolean("gateway_enabled", true)
    }.getOrDefault(true)
}
