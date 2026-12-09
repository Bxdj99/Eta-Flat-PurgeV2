package io.github.mangi.eta.ui.screens.purge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.mangi.eta.R
import io.github.mangi.eta.purge.PurgeRuntime
import io.github.mangi.eta.purge.PurgeStore
import io.github.mangi.eta.ui.components.ScaffoldPage
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.preference.ArrowPreference

/** 场景库列表。 */
@Composable
internal fun PurgeScenesScreen(
    onBack: () -> Unit,
    onEditScene: (String) -> Unit,
) {
    val context = LocalContext.current
    var scenes by remember { mutableStateOf(PurgeStore.scenes(context)) }
    var message by remember { mutableStateOf<String?>(null) }

    ScaffoldPage(
        title = stringResource(R.string.purge_scenes_title),
        onBack = onBack,
    ) {
        item(key = "purge_scenes_summary") {
            SmallTitle(text = stringResource(R.string.purge_scenes_group_summary))
            Card {
                BasicComponent(
                    title = stringResource(R.string.purge_scenes_count),
                    summary = "${scenes.size} 个",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_scenes_chars),
                    summary = "${scenes.sumOf { it.chars }} 字符",
                )
                BasicComponent(
                    title = stringResource(R.string.purge_scenes_order),
                    summary = stringResource(R.string.purge_scenes_order_summary),
                )
            }
        }

        item(key = "purge_scenes_list") {
            SmallTitle(text = stringResource(R.string.purge_scenes_group_list))
            Card {
                if (scenes.isEmpty()) {
                    BasicComponent(title = stringResource(R.string.purge_scenes_empty))
                } else {
                    for (scene in scenes) {
                        ArrowPreference(
                            title = scene.name,
                            summary = "${scene.chars} 字符 · ${scene.preview}",
                            onClick = { onEditScene(scene.name) },
                        )
                    }
                }
            }
        }

        item(key = "purge_scenes_actions") {
            SmallTitle(text = stringResource(R.string.purge_scenes_group_actions))
            Card {
                ArrowPreference(
                    title = stringResource(R.string.purge_scenes_refresh),
                    onClick = {
                        scenes = PurgeStore.scenes(context)
                        message = null
                    },
                )
                ArrowPreference(
                    title = stringResource(R.string.purge_scenes_clear_cache),
                    summary = stringResource(R.string.purge_scenes_clear_cache_summary),
                    onClick = {
                        PurgeRuntime.invalidate()
                        message = "缓存已清除"
                    },
                )
            }
        }

        message?.let { msg ->
            item(key = "purge_scenes_message") {
                BasicComponent(title = msg)
            }
        }
    }
}
