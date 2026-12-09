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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.mangi.eta.R
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 单个场景文件编辑器。 */
@Composable
internal fun PurgeSceneEditorScreen(
    fileName: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var text by remember { mutableStateOf(PurgeStore.readScene(context, fileName)) }
    var original by remember { mutableStateOf(text) }
    var message by remember { mutableStateOf<String?>(null) }

    ScaffoldPage(
        title = fileName,
        onBack = onBack,
    ) {
        item(key = "purge_scene_info") {
            SmallTitle(text = stringResource(R.string.purge_editor_group_info))
            Card {
                BasicComponent(
                    title = stringResource(R.string.purge_editor_chars),
                    summary = "${text.length} 字符",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_editor_dirty),
                    summary = if (text == original) {
                        stringResource(R.string.purge_editor_no_change)
                    } else {
                        stringResource(R.string.purge_editor_changed)
                    },
                )
            }
        }

        item(key = "purge_scene_content") {
            SmallTitle(text = stringResource(R.string.purge_editor_group_content))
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

        item(key = "purge_scene_actions") {
            SmallTitle(text = stringResource(R.string.purge_editor_group_actions))
            Card {
                ArrowPreference(
                    title = stringResource(R.string.purge_editor_save),
                    summary = stringResource(R.string.purge_editor_save_summary),
                    onClick = {
                        message = if (PurgeStore.writeScene(context, fileName, text)) {
                            PurgeRuntime.invalidate()
                            original = text
                            "已保存"
                        } else {
                            "保存失败"
                        }
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.purge_editor_reset),
                    summary = stringResource(R.string.purge_editor_reset_summary),
                    onClick = {
                        message = if (PurgeStore.resetToAsset(context, "scenes/$fileName")) {
                            text = PurgeStore.readScene(context, fileName)
                            original = text
                            PurgeRuntime.invalidate()
                            "已恢复内置版本"
                        } else {
                            "恢复失败"
                        }
                    },
                )
            }
        }

        message?.let { msg ->
            item(key = "purge_scene_message") {
                BasicComponent(title = msg)
            }
        }
    }
}
