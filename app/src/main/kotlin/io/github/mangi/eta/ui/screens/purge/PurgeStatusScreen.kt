package io.github.mangi.eta.ui.screens.purge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

/**
 * 增强体检 · 状态、附加计数、补丁命中与事件流。
 */
@Composable
internal fun PurgeStatusScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(PurgeStore.status(context)) }
    var message by remember { mutableStateOf<String?>(null) }

    ScaffoldPage(
        title = "增强体检",
        onBack = onBack,
    ) {
        item(key = "purge_status_link") {
            SmallTitle(text = "接线层")
            Card {
                BasicComponent(title = "接线层", summary = "PurgeRuntime（同进程直调，无 Xposed）")
                BasicComponent(title = "宿主 Eta", summary = "${status.hostVersionName} (${status.hostVersionCode})")
                BasicComponent(title = "数据目录", summary = status.dir)
            }
        }

        item(key = "purge_status_prompt") {
            SmallTitle(text = "提示词")
            Card {
                BasicComponent(title = "默认附加稿", summary = "${status.promptChars} 字符")
                BasicComponent(title = "实际附加块", summary = "${status.injectChars} 字符（含规则/boost/指令/优先级声明）")
                BasicComponent(title = "清洗补丁", summary = "共 ${status.patchTotal} 项 · 启用 ${status.activeCount} 项")
                BasicComponent(title = "累计命中", summary = "${status.patchHits} 次")
            }
        }

        item(key = "purge_status_inject") {
            SmallTitle(text = "附加")
            Card {
                BasicComponent(title = "附加次数", summary = "${status.injectCount} 次")
                BasicComponent(
                    title = "最近附加",
                    summary = if (status.lastInjectAt > 0) PurgeStore.formatTime(status.lastInjectAt) else "—",
                )
                BasicComponent(title = "最近附加详情", summary = status.lastInjectState)
                BasicComponent(title = "事件流", summary = "${status.eventCount} 条")
            }
        }

        item(key = "purge_status_events") {
            SmallTitle(text = "事件流（最近 8 条）")
            Card {
                for (line in status.eventTail) {
                    BasicComponent(title = line.take(180))
                }
                if (status.eventTail.isEmpty()) BasicComponent(title = "暂无事件")
            }
        }

        item(key = "purge_status_actions") {
            SmallTitle(text = "操作")
            Card {
                ArrowPreference(
                    title = "刷新",
                    onClick = { status = PurgeStore.status(context) },
                )
                ArrowPreference(
                    title = "导出诊断包",
                    summary = "保存到 Download/增强/",
                    onClick = {
                        scope.launch {
                            val f = withContext(Dispatchers.IO) { PurgeStore.exportDiagnostics(context) }
                            message = f?.absolutePath ?: "导出失败"
                        }
                    },
                )
            }
        }

        message?.let { msg ->
            item(key = "purge_status_message") {
                BasicComponent(title = msg)
            }
        }
    }
}
