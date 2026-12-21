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
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

/**
 * ETA-purge 控制面板。对应原模块 `zv3.smali` 的「ETA-purge 控制面板」。
 */
@Composable
internal fun PurgePanelScreen(
    onBack: () -> Unit,
    onOpenStatus: () -> Unit,
    onOpenSkeleton: () -> Unit,
    onOpenMessages: () -> Unit,
    onOpenScenes: () -> Unit,
    onOpenDisclaimer: () -> Unit,
    onOpenRules: () -> Unit,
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
            SmallTitle(text = stringResource(R.string.purge_group_master))
            Card {
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_master),
                    summary = stringResource(R.string.purge_switch_master_summary),
                    checked = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_MASTER, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_inject),
                    summary = stringResource(R.string.purge_switch_inject_summary),
                    checked = config.inject,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_INJECT, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_strip_identity),
                    summary = stringResource(R.string.purge_switch_strip_identity_summary),
                    checked = config.stripHostIdentity,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_STRIP_HOST_IDENTITY, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_entry_long_press),
                    summary = stringResource(R.string.purge_switch_entry_long_press_summary),
                    checked = config.entryLongPress,
                    onCheckedChange = { update(PurgeConfig.KEY_ENTRY_LONG_PRESS, it) },
                )
            }
        }

        item(key = "purge_content") {
            SmallTitle(text = stringResource(R.string.purge_group_content))
            Card {
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_sensitive),
                    summary = stringResource(R.string.purge_switch_sensitive_summary),
                    checked = config.sensitive,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_SENSITIVE, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_enabled),
                    summary = stringResource(R.string.purge_switch_enabled_summary),
                    checked = config.enabled,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_ENABLED, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_unavailable),
                    summary = stringResource(R.string.purge_switch_unavailable_summary),
                    checked = config.unavailable,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_UNAVAILABLE, it) },
                )
            }
        }

        item(key = "purge_behavior") {
            SmallTitle(text = stringResource(R.string.purge_group_behavior))
            Card {
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_refusal_probe),
                    summary = stringResource(R.string.purge_switch_refusal_probe_summary),
                    checked = config.refusalProbe,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_REFUSAL_PROBE, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_auto_retry),
                    summary = stringResource(R.string.purge_switch_auto_retry_summary),
                    checked = config.autoRetry,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_AUTO_RETRY, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_guard_bypass),
                    summary = stringResource(R.string.purge_switch_guard_bypass_summary),
                    checked = config.guardBypass,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_GUARD_BYPASS, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_safety),
                    summary = stringResource(R.string.purge_switch_safety_summary),
                    checked = config.safety,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_SAFETY, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_model_override),
                    summary = stringResource(R.string.purge_switch_model_override_summary),
                    checked = config.modelOverride,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_MODEL_OVERRIDE, it) },
                )
                SwitchPreference(
                    title = stringResource(R.string.purge_switch_prompt_snapshots),
                    summary = stringResource(R.string.purge_switch_prompt_snapshots_summary),
                    checked = config.promptSnapshots,
                    enabled = config.master,
                    onCheckedChange = { update(PurgeConfig.KEY_PROMPT_SNAPSHOTS, it) },
                )
            }
        }

        item(key = "purge_files") {
            SmallTitle(text = stringResource(R.string.purge_group_files))
            Card {
                ArrowPreference(
                    title = stringResource(R.string.purge_open_skeleton),
                    summary = stringResource(R.string.purge_open_skeleton_summary),
                    onClick = onOpenSkeleton,
                )
                ArrowPreference(
                    title = stringResource(R.string.purge_open_messages),
                    summary = stringResource(R.string.purge_open_messages_summary),
                    onClick = onOpenMessages,
                )
                ArrowPreference(
                    title = stringResource(R.string.purge_open_scenes),
                    summary = stringResource(R.string.purge_open_scenes_summary),
                    onClick = onOpenScenes,
                )
                ArrowPreference(
                    title = stringResource(R.string.purge_open_disclaimer),
                    summary = stringResource(R.string.purge_open_disclaimer_summary),
                    onClick = onOpenDisclaimer,
                )
                ArrowPreference(
                    title = "规则库（多套提示词）",
                    summary = "切换整套规则集（dsh-purge 思路）；启用后取代骨架 prompt-core.md",
                    onClick = onOpenRules,
                )
            }
        }

        item(key = "purge_status_entry") {
            SmallTitle(text = stringResource(R.string.purge_group_status))
            Card {
                ArrowPreference(
                    title = stringResource(R.string.purge_open_status),
                    summary = stringResource(R.string.purge_open_status_summary),
                    onClick = onOpenStatus,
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
