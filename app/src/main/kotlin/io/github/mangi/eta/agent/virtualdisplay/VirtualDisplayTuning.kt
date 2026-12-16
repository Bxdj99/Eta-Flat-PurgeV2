package io.github.mangi.eta.agent.virtualdisplay

import io.github.mangi.eta.config.Prefs

/**
 * 虚拟屏的可调参数：当前只有「会话结束后保留多久」。
 *
 * 4.5.0 原实现里 `VirtualDisplayController.release()` 直接 `releaseSession()`，
 * 也就是说 agent 一收尾（会话结束）就立刻拆屏，屏上的应用任务被
 * `FLAG_DESTROY_CONTENT_ON_REMOVAL` 清理掉，正在跑的后台任务（如 aTrust 的登录态页面）
 * 会连窗口一起消失。
 *
 * 这里补回宽限机制：release 只登记一个延时任务，宽限期内再次使用虚拟屏就取消计时；
 * 设成 0 表示「不自动拆」，一直留到用户主动关或进程结束。
 *
 * 取值落在 App 私有的 `eta_agent_preferences`，与其它灵屏开关同一份。
 */
internal object VirtualDisplayTuning {

    const val KEY_GRACE_MINUTES = "agent_virtual_display_grace_minutes"

    /** 默认 30 分钟：够覆盖一次工具停顿时长，又不至于把屏长期钉在系统里。 */
    const val DEFAULT_GRACE_MINUTES = 30

    /** 0 = 不自动拆（常驻）。 */
    val GRACE_OPTIONS = listOf(0, 5, 15, 30, 60, 120, 240)

    fun graceMinutes(): Int = Prefs.getAgentInt(KEY_GRACE_MINUTES, DEFAULT_GRACE_MINUTES)

    fun setGraceMinutes(minutes: Int): Boolean =
        Prefs.setAgentInt(KEY_GRACE_MINUTES, minutes)

    /** 闲置多久之后拆屏；<= 0 表示不自动拆。 */
    fun graceMillis(): Long = graceMinutes().let { if (it <= 0) 0L else it * 60_000L }

    fun graceLabel(minutes: Int): String = when {
        minutes <= 0 -> "常驻（不自动关闭）"
        minutes < 60 -> "$minutes 分钟"
        minutes == 60 -> "1 小时"
        minutes < 1440 -> "${minutes / 60} 小时"
        else -> "$minutes 分钟"
    }
}