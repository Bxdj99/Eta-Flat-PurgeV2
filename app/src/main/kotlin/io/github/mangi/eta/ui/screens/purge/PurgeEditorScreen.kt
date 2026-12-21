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
import io.github.mangi.eta.purge.PurgeConfig
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 文本字段/文件编辑器：支持 config 里的文本字段与 default-prompt.txt 文件。 */
@Composable
internal fun PurgeEditorScreen(
    fileName: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val isField = fileName in setOf("prompt_text", "rules_text", "boost_text", "rewrites_json")
    fun read(): String {
        if (!isField) return PurgeStore.readText(context, fileName)
        val cfg = PurgeStore.loadConfig(context)
        return when (fileName) {
            "prompt_text" -> cfg.promptText
            "rules_text" -> cfg.rulesText
            "boost_text" -> cfg.boostText
            else -> cfg.rewritesJson
        }
    }
    fun write(text: String): Boolean {
        if (!isField) return PurgeStore.writeText(context, fileName, text)
        val cfg = PurgeStore.loadConfig(context)
        val next = when (fileName) {
            "prompt_text" -> cfg.copy(promptText = text)
            "rules_text" -> cfg.copy(rulesText = text)
            "boost_text" -> cfg.copy(boostText = text)
            else -> cfg.copy(rewritesJson = text)
        }
        return PurgeStore.saveConfig(context, next)
    }
    val title = when (fileName) {
        "prompt_text" -> "默认提示词"
        "rules_text" -> "规则段"
        "boost_text" -> "强化文本"
        "rewrites_json" -> "自定义替换规则"
        else -> fileName
    }
    var text by remember { mutableStateOf(read()) }
    var original by remember { mutableStateOf(text) }
    var message by remember { mutableStateOf<String?>(null) }

    ScaffoldPage(
        title = title,
        onBack = onBack,
    ) {
        item(key = "purge_editor_info") {
            SmallTitle(text = "状态")
            Card {
                BasicComponent(title = "字符数", summary = "${text.length}")
                BasicComponent(
                    title = "修改状态",
                    summary = if (text == original) "未修改" else "已修改，未保存",
                )
                if (isField) {
                    BasicComponent(
                        title = "说明",
                        summary = when (fileName) {
                            "prompt_text" -> "留空 = 使用内置 default-prompt.txt"
                            "rules_text" -> "写进 <purge_rules> 段，每行一条个人规则"
                            "boost_text" -> "追加在注入块末尾"
                            else -> "JSON 数组，每项 {from,to,regex}"
                        },
                    )
                }
            }
        }

        item(key = "purge_editor_content") {
            SmallTitle(text = "内容")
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

        item(key = "purge_editor_actions") {
            SmallTitle(text = "操作")
            Card {
                ArrowPreference(
                    title = "保存",
                    summary = "保存后下一轮请求生效",
                    onClick = {
                        message = if (write(text)) {
                            PurgeRuntime.invalidate()
                            original = text
                            "已保存"
                        } else {
                            "保存失败"
                        }
                    },
                )
                ArrowPreference(
                    title = "恢复内置版本",
                    summary = if (isField) "清空该字段（回到默认）" else "用 assets 里的文件覆盖",
                    onClick = {
                        message = if (isField) {
                            if (write("")) {
                                text = ""
                                original = ""
                                PurgeRuntime.invalidate()
                                "已恢复默认"
                            } else "恢复失败"
                        } else if (PurgeStore.resetToAsset(context, fileName)) {
                            text = PurgeStore.readText(context, fileName)
                            original = text
                            PurgeRuntime.invalidate()
                            "已恢复内置版本"
                        } else "恢复失败"
                    },
                )
                ArrowPreference(
                    title = "重新读取",
                    onClick = {
                        text = read()
                        original = text
                        message = null
                    },
                )
            }
        }

        message?.let { msg ->
            item(key = "purge_editor_message") {
                BasicComponent(title = msg)
            }
        }
    }
}
