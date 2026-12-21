package io.github.mangi.eta.ui.screens.purge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.mangi.eta.R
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
 * ETA-purge 内嵌体检 · PurgeRuntime。对应原模块 `un6.smali`。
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
        title = stringResource(R.string.purge_status_title),
        onBack = onBack,
    ) {
        item(key = "purge_status_link") {
            SmallTitle(text = stringResource(R.string.purge_status_group_link))
            Card {
                BasicComponent(
                    title = stringResource(R.string.purge_status_layer),
                    summary = "PurgeRuntime（同进程直调，无 Xposed）",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_host),
                    summary = "${status.hostVersionName} (${status.hostVersionCode})",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_dir),
                    summary = status.dir,
                )
            }
        }

        item(key = "purge_status_prompt") {
            SmallTitle(text = stringResource(R.string.purge_status_group_prompt))
            Card {
                BasicComponent(
                    title = "当前生效",
                    summary = (status.activeRule?.let { "规则 $it" } ?: "骨架 prompt-core.md") +
                        " · 生效 ${status.effectiveChars} 字符（规则库 ${status.ruleCount} 套）",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_skeleton_chars),
                    summary = "${status.promptChars} 字符",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_scenes),
                    summary = "${status.sceneCount} 个 · ${status.sceneChars} 字符",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_placeholder),
                    summary = if (status.skeletonHasScenes) {
                        stringResource(R.string.purge_status_yes)
                    } else {
                        stringResource(R.string.purge_status_no)
                    },
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_fallback),
                    summary = if (status.skeletonHasFallback) {
                        stringResource(R.string.purge_status_yes)
                    } else {
                        stringResource(R.string.purge_status_no)
                    },
                )
            }
        }

        item(key = "purge_status_inject") {
            SmallTitle(text = stringResource(R.string.purge_status_group_inject))
            Card {
                BasicComponent(
                    title = stringResource(R.string.purge_status_inject_count),
                    summary = "${status.injectCount} 次",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_last_inject),
                    summary = if (status.lastInjectAt > 0) {
                        PurgeStore.formatTime(status.lastInjectAt)
                    } else {
                        stringResource(R.string.purge_status_none)
                    },
                )
                BasicComponent(
                    title = stringResource(R.string.purge_status_last_bytes),
                    summary = "${status.lastInjectState} · ${status.lastInjectBytes} 字符 · 消息 ${status.lastMsgs} 条",
                )
            }
        }

        item(key = "purge_status_files") {
            SmallTitle(text = stringResource(R.string.purge_status_group_files))
            Card {
                for ((name, size) in status.files) {
                    BasicComponent(
                        title = name,
                        summary = if (size < 0) {
                            stringResource(R.string.purge_status_missing)
                        } else {
                            "$size 字节"
                        },
                    )
                }
            }
        }

        item(key = "purge_status_events") {
            SmallTitle(text = stringResource(R.string.purge_status_group_events))
            Card {
                BasicComponent(
                    title = stringResource(R.string.purge_status_event_count),
                    summary = "${status.eventCount} 条",
                )
                if (status.eventTail.isEmpty()) {
                    BasicComponent(title = stringResource(R.string.purge_status_no_events))
                } else {
                    for (line in status.eventTail) {
                        BasicComponent(title = line.take(160))
                    }
                }
            }
        }

        item(key = "purge_status_actions") {
            SmallTitle(text = stringResource(R.string.purge_status_group_actions))
            Card {
                ArrowPreference(
                    title = stringResource(R.string.purge_status_refresh),
                    onClick = {
                        status = PurgeStore.status(context)
                        message = null
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.purge_status_export),
                    summary = stringResource(R.string.purge_status_export_summary),
                    onClick = {
                        scope.launch {
                            val file = withContext(Dispatchers.IO) {
                                PurgeStore.exportDiagnostics(context)
                            }
                            message = if (file != null) "已导出：${file.name}" else "导出失败"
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
