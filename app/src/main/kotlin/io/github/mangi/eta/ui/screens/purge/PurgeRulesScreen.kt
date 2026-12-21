package io.github.mangi.eta.ui.screens.purge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 规则库列表（dsh-purge rules 思路）：启用了某套规则就取代骨架 prompt-core.md。 */
@Composable
internal fun PurgeRulesScreen(
    onBack: () -> Unit,
    onEditRule: (String) -> Unit,
) {
    val context = LocalContext.current
    var rules by remember { mutableStateOf(PurgeStore.rules(context)) }
    var active by remember { mutableStateOf(PurgeStore.activeRule(context)) }
    var effectiveChars by remember { mutableStateOf(PurgeRuntime.prompt()?.length ?: 0) }
    var message by remember { mutableStateOf<String?>(null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val reload: () -> Unit = {
        rules = PurgeStore.rules(context)
        active = PurgeStore.activeRule(context)
        effectiveChars = PurgeRuntime.prompt()?.length ?: 0
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reload()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    ScaffoldPage(
        title = "规则库",
        onBack = onBack,
    ) {
        item(key = "purge_rules_info") {
            SmallTitle(text = "当前生效")
            Card {
                BasicComponent(
                    title = if (active == null) "骨架 prompt-core.md" else "规则 $active",
                    summary = (if (active == null) "未启用规则集，使用骨架 + scenes 场景库" else "已启用规则集（取代骨架）") +
                        " · 实际生效 $effectiveChars 字符",
                )
            }
        }

        item(key = "purge_rules_list") {
            SmallTitle(text = "规则集（点击进入编辑/启用）")
            Card {
                if (rules.isEmpty()) {
                    BasicComponent(title = "暂无规则")
                } else {
                    for (rule in rules) {
                        ArrowPreference(
                            title = if (rule.active) "✓ ${rule.id}" else rule.id,
                            summary = "${rule.chars} 字符 · ${rule.preview}",
                            onClick = { onEditRule(rule.id) },
                        )
                    }
                }
            }
        }

        item(key = "purge_rules_actions") {
            SmallTitle(text = "操作")
            Card {
                ArrowPreference(
                    title = "取消启用（回到骨架 prompt-core.md）",
                    summary = if (active == null) "当前已未启用规则集" else "停用当前规则集",
                    onClick = {
                        message = if (PurgeStore.setActiveRule(context, null)) {
                            PurgeRuntime.invalidate()
                            PurgeRuntime.writeStatus(context)
                            reload()
                            "已取消启用"
                        } else {
                            "操作失败"
                        }
                    },
                )
                ArrowPreference(
                    title = "刷新列表",
                    onClick = {
                        reload()
                        message = null
                    },
                )
                ArrowPreference(
                    title = "清除提示词缓存",
                    summary = "让下一轮请求立即重读规则/骨架",
                    onClick = {
                        PurgeRuntime.invalidate()
                        reload()
                        message = "缓存已清除"
                    },
                )
            }
        }

        message?.let { msg ->
            item(key = "purge_rules_message") {
                BasicComponent(title = msg)
            }
        }
    }
}
