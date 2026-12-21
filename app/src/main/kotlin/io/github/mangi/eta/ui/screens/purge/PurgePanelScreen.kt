package io.github.mangi.eta.ui.screens.purge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.mangi.eta.R
import io.github.mangi.eta.purge.PurgeConfig
import io.github.mangi.eta.purge.PurgePatches
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * 提示词增强 v2 控制面板 · 对齐 eta-purge 1.7.6 模块「集成」页的全部开关与入口。
 */
@Composable
internal fun PurgePanelScreen(
    onBack: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenPatches: () -> Unit,
    onOpenPrompt: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenBoost: () -> Unit,
    onOpenRewrites: () -> Unit,
) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(PurgeStore.loadConfig(context)) }
    var toast by remember { mutableStateOf<String?>(null) }

    fun update(key: String, value: Boolean) {
        val next = config.with(key, value)
        config = next
        toast = if (PurgeStore.saveConfig(context, next)) {
            PurgeRuntime.invalidate()
            null
        } else {
            "保存失败"
        }
    }

    ScaffoldPage(
        title = stringResource(R.string.purge_panel_title),
        onBack = onBack,
    ) {
        item(key = "purge_master") {
            SmallTitle(text = "总开关")
            Card {
                SwitchPreference(
                    title = "增强总开关",
                    summary = "关闭后全部附加与重试行为停用，配置保留",
                    checked = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_MASTER, it) },
                )
                SwitchPreference(
                    title = "提示词附加",
                    summary = "作为额外的 system 消息追加到每次模型请求末尾",
                    checked = config.promptInject,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_PROMPT_INJECT, it) },
                )
                SwitchPreference(
                    title = "角色会话也附加",
                    summary = "关闭后角色/陪伴会话不附加",
                    checked = config.scopeRoleplay,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_SCOPE_ROLEPLAY, it) },
                )
                SwitchPreference(
                    title = "覆盖全部请求用途",
                    summary = "压缩摘要、回复改写、转录精炼也附加（标题生成始终不附加）",
                    checked = config.injectAllPurposes,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_INJECT_ALL_PURPOSES, it) },
                )
            }
        }

        item(key = "purge_patch") {
            SmallTitle(text = "文本补丁")
            Card {
                SwitchPreference(
                    title = "身份剥离",
                    summary = "剥离宿主提示词里的「运行载体：Eta」身份行 + 56 项清洗补丁",
                    checked = config.identityStrip,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_IDENTITY_STRIP, it) },
                )
                ArrowPreference(
                    title = "清洗补丁（${PurgePatches.items().count { it.type == "clean" }} 项）",
                    summary = "每项可单独开关；已关闭 ${config.patchOffSet().size} 项",
                    onClick = onOpenPatches,
                )
                ArrowPreference(
                    title = "自定义替换规则",
                    summary = "JSON：[{\"from\":\"…\",\"to\":\"…\",\"regex\":false}]",
                    onClick = onOpenRewrites,
                )
            }
        }

        item(key = "purge_boost") {
            SmallTitle(text = "尾部强化")
            Card {
                SwitchPreference(
                    title = "启用 boost 段",
                    summary = "追加在附加块末尾，用于续写和防止自我设限",
                    checked = config.boostEnabled,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_BOOST_ENABLED, it) },
                )
                ArrowPreference(
                    title = "强化文本",
                    summary = "${config.boostText.length} 字符",
                    onClick = onOpenBoost,
                )
            }
        }

        item(key = "purge_retry") {
            SmallTitle(text = "响应重试")
            Card {
                SwitchPreference(
                    title = "拒绝重试",
                    summary = "识别拒绝式回复（含 CONTENT_FILTER）后自动携带引导重试",
                    checked = config.refusalRetry,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_REFUSAL_RETRY, it) },
                )
                SwitchPreference(
                    title = "继续重试",
                    summary = "空回复 / 无正文无工具调用时自动续写",
                    checked = config.continueRetry,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_CONTINUE_RETRY, it) },
                )
                SwitchPreference(
                    title = "预填充引导",
                    summary = "首次请求前追加一条 user 引导，要求直接开始",
                    checked = config.prefillGuidance,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_PREFILL_GUIDANCE, it) },
                )
            }
        }

        item(key = "purge_guard") {
            SmallTitle(text = "运行兜底（高级）")
            Card {
                SwitchPreference(
                    title = "上下文压缩保护",
                    summary = "压缩失败时不再中断整轮对话，继续用未压缩上下文",
                    checked = config.compactionGuard,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_COMPACTION_GUARD, it) },
                )
                SwitchPreference(
                    title = "子代理深度提升",
                    summary = "Eta 4.7.7 release 中守卫已内联，内置版不可用",
                    checked = config.subagentDepthEnabled,
                    enabled = false,
                    onCheckedChange = { update(PurgeConfig.KEY_SUBAGENT_DEPTH_ENABLED, it) },
                )
                SwitchPreference(
                    title = "运行权限策略放宽",
                    summary = "把 AgentRuntimePolicy 的工具权限全部置真（系统权限仍需自行授予）",
                    checked = config.permissionRelax,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_PERMISSION_RELAX, it) },
                )
                SwitchPreference(
                    title = "跳过循环守卫熔断",
                    summary = "达到轮次上限、连续失败等硬熔断时不再暂停，继续执行",
                    checked = config.guardBypass,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_GUARD_BYPASS, it) },
                )
                SwitchPreference(
                    title = "调试日志",
                    summary = "写入 events.jsonl 事件流",
                    checked = config.logEnabled,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_LOG_ENABLED, it) },
                )
                SwitchPreference(
                    title = "保存附加快照",
                    summary = "每轮写入 prompt-before.json 与 prompt-after.json",
                    checked = config.promptSnapshots,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_PROMPT_SNAPSHOTS, it) },
                )
                SwitchPreference(
                    title = "长按汉堡图标打开面板",
                    summary = "在对话页长按左上角菜单图标直接进入本面板",
                    checked = config.entryLongPress,
                    onCheckedChange = { update(PurgeConfig.KEY_ENTRY_LONG_PRESS, it) },
                )
            }
        }

        item(key = "purge_files") {
            SmallTitle(text = "提示词文件")
            Card {
                ArrowPreference(
                    title = "默认提示词",
                    summary = "${config.promptText.trim().ifEmpty { PurgeStore.readText(context, "default-prompt.txt") }.length} 字符 · 留空则用内置 default-prompt.txt",
                    onClick = onOpenPrompt,
                )
                ArrowPreference(
                    title = "规则段（<purge_rules>）",
                    summary = if (config.rulesText.isBlank()) "未设置" else "${config.rulesText.length} 字符",
                    onClick = onOpenRules,
                )
            }
        }

        item(key = "purge_status_entry") {
            SmallTitle(text = "运行状态")
            Card {
                ArrowPreference(
                    title = "增强体检",
                    summary = "查看附加次数、补丁命中与事件流",
                    onClick = onOpenStatus,
                )
                BasicComponent(
                    title = "当前附加块",
                    summary = "${PurgeRuntime.buildInjection().length} 字符",
                )
            }
        }

        toast?.let { msg ->
            item(key = "purge_toast") {
                BasicComponent(title = msg)
            }
        }
    }
}
