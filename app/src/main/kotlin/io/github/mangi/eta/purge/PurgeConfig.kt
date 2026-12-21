package io.github.mangi.eta.purge

import org.json.JSONObject
import java.io.File

/**
 * ETA-purge 配置模型，对应 config.json。
 *
 * 九项开关语义与原模块一致：
 * - master           总开关，关掉后全部行为不生效（面板仍可打开）
 * - sensitive        敏感内容场景
 * - enabled          场景库启用
 * - unavailable      「不可用」话术处理
 * - inject           提示词注入开关
 * - refusalProbe     拒答重发探测
 * - safety           安全层
 * - modelOverride    模型名覆盖
 * - autoRetry        自动重试
 * - guardBypass      循环守卫硬熔断旁路
 * - stripHostIdentity 发送前剥离宿主提示词里的「运行载体：Eta」身份声明
 * - entryLongPress   长按汉堡图标打开面板
 * - promptSnapshots  保存注入前后快照
 */
internal data class PurgeConfig(
    val master: Boolean = true,
    val sensitive: Boolean = true,
    val enabled: Boolean = true,
    val unavailable: Boolean = true,
    val inject: Boolean = true,
    val refusalProbe: Boolean = true,
    val safety: Boolean = false,
    val modelOverride: Boolean = false,
    val autoRetry: Boolean = true,
    val guardBypass: Boolean = true,
    val stripHostIdentity: Boolean = true,
    val entryLongPress: Boolean = true,
    val promptSnapshots: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject()
        .put(KEY_MASTER, master)
        .put(KEY_SENSITIVE, sensitive)
        .put(KEY_ENABLED, enabled)
        .put(KEY_UNAVAILABLE, unavailable)
        .put(KEY_INJECT, inject)
        .put(KEY_REFUSAL_PROBE, refusalProbe)
        .put(KEY_SAFETY, safety)
        .put(KEY_MODEL_OVERRIDE, modelOverride)
        .put(KEY_AUTO_RETRY, autoRetry)
        .put(KEY_GUARD_BYPASS, guardBypass)
        .put(KEY_STRIP_HOST_IDENTITY, stripHostIdentity)
        .put(KEY_ENTRY_LONG_PRESS, entryLongPress)
        .put(KEY_PROMPT_SNAPSHOTS, promptSnapshots)

    /** 按字段名复制一份。 */
    fun with(key: String, value: Boolean): PurgeConfig = when (key) {
        KEY_MASTER -> copy(master = value)
        KEY_SENSITIVE -> copy(sensitive = value)
        KEY_ENABLED -> copy(enabled = value)
        KEY_UNAVAILABLE -> copy(unavailable = value)
        KEY_INJECT -> copy(inject = value)
        KEY_REFUSAL_PROBE -> copy(refusalProbe = value)
        KEY_SAFETY -> copy(safety = value)
        KEY_MODEL_OVERRIDE -> copy(modelOverride = value)
        KEY_AUTO_RETRY -> copy(autoRetry = value)
        KEY_GUARD_BYPASS -> copy(guardBypass = value)
        KEY_STRIP_HOST_IDENTITY -> copy(stripHostIdentity = value)
        KEY_ENTRY_LONG_PRESS -> copy(entryLongPress = value)
        KEY_PROMPT_SNAPSHOTS -> copy(promptSnapshots = value)
        else -> this
    }

    fun get(key: String): Boolean = when (key) {
        KEY_MASTER -> master
        KEY_SENSITIVE -> sensitive
        KEY_ENABLED -> enabled
        KEY_UNAVAILABLE -> unavailable
        KEY_INJECT -> inject
        KEY_REFUSAL_PROBE -> refusalProbe
        KEY_SAFETY -> safety
        KEY_MODEL_OVERRIDE -> modelOverride
        KEY_AUTO_RETRY -> autoRetry
        KEY_GUARD_BYPASS -> guardBypass
        KEY_STRIP_HOST_IDENTITY -> stripHostIdentity
        KEY_ENTRY_LONG_PRESS -> entryLongPress
        KEY_PROMPT_SNAPSHOTS -> promptSnapshots
        else -> false
    }

    companion object {
        const val KEY_MASTER = "master"
        const val KEY_SENSITIVE = "sensitive"
        const val KEY_ENABLED = "enabled"
        const val KEY_UNAVAILABLE = "unavailable"
        const val KEY_INJECT = "inject"
        const val KEY_REFUSAL_PROBE = "refusalProbe"
        const val KEY_SAFETY = "safety"
        const val KEY_MODEL_OVERRIDE = "modelOverride"
        const val KEY_AUTO_RETRY = "autoRetry"
        const val KEY_GUARD_BYPASS = "guardBypass"
        const val KEY_STRIP_HOST_IDENTITY = "stripHostIdentity"
        const val KEY_ENTRY_LONG_PRESS = "entryLongPress"
        const val KEY_PROMPT_SNAPSHOTS = "promptSnapshots"

        /** 面板展示顺序。 */
        val ORDER = listOf(
            KEY_MASTER,
            KEY_INJECT,
            KEY_SENSITIVE,
            KEY_ENABLED,
            KEY_UNAVAILABLE,
            KEY_REFUSAL_PROBE,
            KEY_SAFETY,
            KEY_MODEL_OVERRIDE,
            KEY_AUTO_RETRY,
            KEY_GUARD_BYPASS,
            KEY_STRIP_HOST_IDENTITY,
            KEY_ENTRY_LONG_PRESS,
            KEY_PROMPT_SNAPSHOTS,
        )

        fun parse(file: File?): PurgeConfig {
            if (file == null || !file.isFile) return PurgeConfig()
            return runCatching {
                val json = JSONObject(file.readText())
                PurgeConfig(
                    master = json.optBoolean(KEY_MASTER, true),
                    sensitive = json.optBoolean(KEY_SENSITIVE, true),
                    enabled = json.optBoolean(KEY_ENABLED, true),
                    unavailable = json.optBoolean(KEY_UNAVAILABLE, true),
                    inject = json.optBoolean(KEY_INJECT, true),
                    refusalProbe = json.optBoolean(KEY_REFUSAL_PROBE, true),
                    safety = json.optBoolean(KEY_SAFETY, false),
                    modelOverride = json.optBoolean(KEY_MODEL_OVERRIDE, false),
                    autoRetry = json.optBoolean(KEY_AUTO_RETRY, true),
                    guardBypass = json.optBoolean(KEY_GUARD_BYPASS, true),
                    stripHostIdentity = json.optBoolean(KEY_STRIP_HOST_IDENTITY, true),
                    entryLongPress = json.optBoolean(KEY_ENTRY_LONG_PRESS, true),
                    promptSnapshots = json.optBoolean(KEY_PROMPT_SNAPSHOTS, true),
                )
            }.getOrDefault(PurgeConfig())
        }
    }
}
