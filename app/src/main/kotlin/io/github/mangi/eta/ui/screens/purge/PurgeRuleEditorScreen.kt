package io.github.mangi.eta.ui.screens.purge

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 单个规则集编辑器。 */
@Composable
internal fun PurgeRuleEditorScreen(
    ruleId: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(PurgeStore.readRule(context, ruleId)) }
    var original by remember { mutableStateOf(text) }
    var active by remember { mutableStateOf(PurgeStore.activeRule(context) == ruleId) }
    var message by remember { mutableStateOf<String?>(null) }

    ScaffoldPage(
        title = ruleId,
        onBack = onBack,
    ) {
        item(key = "purge_rule_info") {
            SmallTitle(text = "规则信息")
            Card {
                BasicComponent(title = "字符数", summary = "${text.length} 字符")
                BasicComponent(
                    title = "改动",
                    summary = if (text == original) "无改动" else "有未保存改动",
                )
                BasicComponent(
                    title = "启用状态",
                    summary = if (active) "当前启用中" else "未启用",
                )
            }
        }

        item(key = "purge_rule_content") {
            SmallTitle(text = "规则正文")
            Card {
                BasicTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                )
            }
        }

        item(key = "purge_rule_actions") {
            SmallTitle(text = "操作")
            Card {
                ArrowPreference(
                    title = "保存",
                    summary = "写入规则文件并让下一轮请求生效",
                    onClick = {
                        message = if (PurgeStore.writeRule(context, ruleId, text)) {
                            PurgeRuntime.invalidate()
                            PurgeRuntime.writeStatus(context)
                            original = text
                            "已保存（下一轮请求生效）"
                        } else {
                            "保存失败"
                        }
                    },
                )
                ArrowPreference(
                    title = "启用此规则",
                    summary = "取代骨架 prompt-core.md 作为注入提示词",
                    onClick = {
                        if (!PurgeStore.writeRule(context, ruleId, text)) {
                            message = "保存失败，未启用"
                        } else {
                            message = if (PurgeStore.setActiveRule(context, ruleId)) {
                                PurgeRuntime.invalidate()
                                PurgeRuntime.writeStatus(context)
                                original = text
                                active = true
                                "已保存并启用（下一轮请求生效）"
                            } else {
                                "启用失败"
                            }
                        }
                    },
                )
                ArrowPreference(
                    title = "停用此规则",
                    summary = "回到骨架 prompt-core.md",
                    onClick = {
                        message = if (PurgeStore.setActiveRule(context, null)) {
                            PurgeRuntime.invalidate()
                            PurgeRuntime.writeStatus(context)
                            active = false
                            "已停用"
                        } else {
                            "操作失败"
                        }
                    },
                )
                ArrowPreference(
                    title = "重新载入",
                    onClick = {
                        text = PurgeStore.readRule(context, ruleId)
                        original = text
                        active = PurgeStore.activeRule(context) == ruleId
                        message = null
                    },
                )
            }
        }

        message?.let { msg ->
            item(key = "purge_rule_message") {
                BasicComponent(title = msg)
            }
        }
    }
}
