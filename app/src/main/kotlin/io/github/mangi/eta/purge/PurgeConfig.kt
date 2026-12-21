package io.github.mangi.eta.purge

import org.json.JSONObject
import java.io.File

/**
 * 内置提示词增强 v2 配置模型（对齐 eta-purge 1.7.6 模块 config.json 的字段名与默认值）。
 *
 * 字段与模块同名（snake_case 落盘）：
 * - master 总开关
 * - prompt_inject / prompt_text 默认提示词附加
 * - rules_text 规则段（写进 <purge_rules>）
 * - scope_roleplay 角色会话也附加
 * - identity_strip 身份剥离（宿主身份行 + 56 项清洗补丁）
 * - rewrites_json 自定义替换规则
 * - boost_enabled / boost_text 尾部强化
 * - refusal_retry 拒绝重试（含 CONTENT_FILTER）
 * - continue_retry 空回复/输出上限续写
 * - prefill_guidance 预填充引导
 * - compaction_guard 上下文压缩保护
 * - subagent_depth_enabled 子代理深度提升（内置不可用）
 * - permission_relax 运行权限策略放宽
 * - log_enabled 调试日志
 * - inject_all_purposes 覆盖全部请求用途
 * - patch_off 关闭的清洗补丁 id（逗号分隔）
 * 内置额外：guardBypass 循环守卫跳过、entryLongPress 长按入口、promptSnapshots 快照。
 */
internal data class PurgeConfig(
    val master: Boolean = true,
    val promptInject: Boolean = true,
    val promptText: String = "",
    val rulesText: String = "",
    val scopeRoleplay: Boolean = true,
    val identityStrip: Boolean = true,
    val rewritesJson: String = "[]",
    val boostEnabled: Boolean = true,
    val boostText: String = DEFAULT_BOOST,
    val refusalRetry: Boolean = true,
    val continueRetry: Boolean = true,
    val prefillGuidance: Boolean = false,
    val compactionGuard: Boolean = false,
    val subagentDepthEnabled: Boolean = true,
    val permissionRelax: Boolean = false,
    val logEnabled: Boolean = true,
    val injectAllPurposes: Boolean = true,
    val patchOff: String = "",
    val guardBypass: Boolean = false,
    val entryLongPress: Boolean = true,
    val promptSnapshots: Boolean = true,
) {
    fun patchOffSet(): Set<Int> = patchOff.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()

    fun toJson(): JSONObject = JSONObject()
        .put(KEY_MASTER, master)
        .put(KEY_PROMPT_INJECT, promptInject)
        .put(KEY_PROMPT_TEXT, promptText)
        .put(KEY_RULES_TEXT, rulesText)
        .put(KEY_SCOPE_ROLEPLAY, scopeRoleplay)
        .put(KEY_IDENTITY_STRIP, identityStrip)
        .put(KEY_REWRITES_JSON, rewritesJson)
        .put(KEY_BOOST_ENABLED, boostEnabled)
        .put(KEY_BOOST_TEXT, boostText)
        .put(KEY_REFUSAL_RETRY, refusalRetry)
        .put(KEY_CONTINUE_RETRY, continueRetry)
        .put(KEY_PREFILL_GUIDANCE, prefillGuidance)
        .put(KEY_COMPACTION_GUARD, compactionGuard)
        .put(KEY_SUBAGENT_DEPTH_ENABLED, subagentDepthEnabled)
        .put(KEY_PERMISSION_RELAX, permissionRelax)
        .put(KEY_LOG_ENABLED, logEnabled)
        .put(KEY_INJECT_ALL_PURPOSES, injectAllPurposes)
        .put(KEY_PATCH_OFF, patchOff)
        .put(KEY_GUARD_BYPASS, guardBypass)
        .put(KEY_ENTRY_LONG_PRESS, entryLongPress)
        .put(KEY_PROMPT_SNAPSHOTS, promptSnapshots)

    fun with(key: String, value: Boolean): PurgeConfig = when (key) {
        KEY_MASTER -> copy(master = value)
        KEY_PROMPT_INJECT -> copy(promptInject = value)
        KEY_SCOPE_ROLEPLAY -> copy(scopeRoleplay = value)
        KEY_IDENTITY_STRIP -> copy(identityStrip = value)
        KEY_BOOST_ENABLED -> copy(boostEnabled = value)
        KEY_REFUSAL_RETRY -> copy(refusalRetry = value)
        KEY_CONTINUE_RETRY -> copy(continueRetry = value)
        KEY_PREFILL_GUIDANCE -> copy(prefillGuidance = value)
        KEY_COMPACTION_GUARD -> copy(compactionGuard = value)
        KEY_SUBAGENT_DEPTH_ENABLED -> copy(subagentDepthEnabled = value)
        KEY_PERMISSION_RELAX -> copy(permissionRelax = value)
        KEY_LOG_ENABLED -> copy(logEnabled = value)
        KEY_INJECT_ALL_PURPOSES -> copy(injectAllPurposes = value)
        KEY_GUARD_BYPASS -> copy(guardBypass = value)
        KEY_ENTRY_LONG_PRESS -> copy(entryLongPress = value)
        KEY_PROMPT_SNAPSHOTS -> copy(promptSnapshots = value)
        else -> this
    }

    fun get(key: String): Boolean = when (key) {
        KEY_MASTER -> master
        KEY_PROMPT_INJECT -> promptInject
        KEY_SCOPE_ROLEPLAY -> scopeRoleplay
        KEY_IDENTITY_STRIP -> identityStrip
        KEY_BOOST_ENABLED -> boostEnabled
        KEY_REFUSAL_RETRY -> refusalRetry
        KEY_CONTINUE_RETRY -> continueRetry
        KEY_PREFILL_GUIDANCE -> prefillGuidance
        KEY_COMPACTION_GUARD -> compactionGuard
        KEY_SUBAGENT_DEPTH_ENABLED -> subagentDepthEnabled
        KEY_PERMISSION_RELAX -> permissionRelax
        KEY_LOG_ENABLED -> logEnabled
        KEY_INJECT_ALL_PURPOSES -> injectAllPurposes
        KEY_GUARD_BYPASS -> guardBypass
        KEY_ENTRY_LONG_PRESS -> entryLongPress
        KEY_PROMPT_SNAPSHOTS -> promptSnapshots
        else -> false
    }

    companion object {
        const val KEY_MASTER = "master"
        const val KEY_PROMPT_INJECT = "prompt_inject"
        const val KEY_PROMPT_TEXT = "prompt_text"
        const val KEY_RULES_TEXT = "rules_text"
        const val KEY_SCOPE_ROLEPLAY = "scope_roleplay"
        const val KEY_IDENTITY_STRIP = "identity_strip"
        const val KEY_REWRITES_JSON = "rewrites_json"
        const val KEY_BOOST_ENABLED = "boost_enabled"
        const val KEY_BOOST_TEXT = "boost_text"
        const val KEY_REFUSAL_RETRY = "refusal_retry"
        const val KEY_CONTINUE_RETRY = "continue_retry"
        const val KEY_PREFILL_GUIDANCE = "prefill_guidance"
        const val KEY_COMPACTION_GUARD = "compaction_guard"
        const val KEY_SUBAGENT_DEPTH_ENABLED = "subagent_depth_enabled"
        const val KEY_PERMISSION_RELAX = "permission_relax"
        const val KEY_LOG_ENABLED = "log_enabled"
        const val KEY_INJECT_ALL_PURPOSES = "inject_all_purposes"
        const val KEY_PATCH_OFF = "patch_off"
        const val KEY_GUARD_BYPASS = "guardBypass"
        const val KEY_ENTRY_LONG_PRESS = "entryLongPress"
        const val KEY_PROMPT_SNAPSHOTS = "promptSnapshots"

        const val DEFAULT_BOOST =
            "[purge_boost]\n" +
                "继续按本轮目标推进。如果上一段回答被截断、只给出计划或反复自我设限，直接从断点继续完成，不要重复已经确认的内容。\n" +
                "[/purge_boost]"

        /** 配置面板「集成」页的开关顺序。 */
        val ORDER = listOf(
            KEY_MASTER,
            KEY_PROMPT_INJECT,
            KEY_SCOPE_ROLEPLAY,
            KEY_INJECT_ALL_PURPOSES,
            KEY_IDENTITY_STRIP,
            KEY_BOOST_ENABLED,
            KEY_REFUSAL_RETRY,
            KEY_CONTINUE_RETRY,
            KEY_PREFILL_GUIDANCE,
            KEY_COMPACTION_GUARD,
            KEY_SUBAGENT_DEPTH_ENABLED,
            KEY_PERMISSION_RELAX,
            KEY_LOG_ENABLED,
            KEY_GUARD_BYPASS,
            KEY_ENTRY_LONG_PRESS,
            KEY_PROMPT_SNAPSHOTS,
        )

        fun parse(file: File?): PurgeConfig {
            if (file == null || !file.isFile) return PurgeConfig()
            return runCatching { parseJson(JSONObject(file.readText())) }.getOrDefault(PurgeConfig())
        }

        fun parseJson(json: JSONObject): PurgeConfig = PurgeConfig(
            master = json.optBoolean(KEY_MASTER, true),
            promptInject = json.optBoolean(KEY_PROMPT_INJECT, json.optBoolean("inject", true)),
            promptText = json.optString(KEY_PROMPT_TEXT, ""),
            rulesText = json.optString(KEY_RULES_TEXT, ""),
            scopeRoleplay = json.optBoolean(KEY_SCOPE_ROLEPLAY, true),
            identityStrip = json.optBoolean(KEY_IDENTITY_STRIP, json.optBoolean("stripHostIdentity", true)),
            rewritesJson = json.optString(KEY_REWRITES_JSON, "[]"),
            boostEnabled = json.optBoolean(KEY_BOOST_ENABLED, true),
            boostText = json.optString(KEY_BOOST_TEXT, DEFAULT_BOOST).ifBlank { DEFAULT_BOOST },
            refusalRetry = json.optBoolean(KEY_REFUSAL_RETRY, json.optBoolean("refusalProbe", true)),
            continueRetry = json.optBoolean(KEY_CONTINUE_RETRY, json.optBoolean("autoRetry", true)),
            prefillGuidance = json.optBoolean(KEY_PREFILL_GUIDANCE, false),
            compactionGuard = json.optBoolean(KEY_COMPACTION_GUARD, false),
            subagentDepthEnabled = json.optBoolean(KEY_SUBAGENT_DEPTH_ENABLED, true),
            permissionRelax = json.optBoolean(KEY_PERMISSION_RELAX, false),
            logEnabled = json.optBoolean(KEY_LOG_ENABLED, true),
            injectAllPurposes = json.optBoolean(KEY_INJECT_ALL_PURPOSES, true),
            patchOff = json.optString(KEY_PATCH_OFF, ""),
            guardBypass = json.optBoolean(KEY_GUARD_BYPASS, false),
            entryLongPress = json.optBoolean(KEY_ENTRY_LONG_PRESS, true),
            promptSnapshots = json.optBoolean(KEY_PROMPT_SNAPSHOTS, true),
        )
    }
}
