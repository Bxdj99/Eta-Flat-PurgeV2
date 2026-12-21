package io.github.mangi.eta.ui.screens.purge

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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
 * 清洗补丁页 · 56 项注入/清洗补丁逐项开关（对齐模块「清洗 56」页）。
 */
@Composable
internal fun PurgePatchesScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var off by remember { mutableStateOf(PurgeStore.patchOff(context)) }
    var rev by remember { mutableStateOf(0) }
    val items = remember(rev) { PurgePatches.items() }
    val status = remember(rev) { PurgePatches.statusSnapshot() }
    val hits = remember(rev) { PurgePatches.hitsSnapshot() }

    fun toggle(id: Int, enabled: Boolean) {
        off = if (enabled) off - id else off + id
        PurgeStore.setPatchEnabled(context, id, enabled)
        rev++
    }

    ScaffoldPage(
        title = "清洗补丁",
        onBack = onBack,
    ) {
        item(key = "patches_info") {
            SmallTitle(text = "注入 / 清洗补丁（${items.count { it.type == "clean" }} 项）")
            Card {
                BasicComponent(
                    title = "启用 ${items.count { it.type == "clean" && it.id !in off }} 项",
                    summary = "关闭 ${off.size} 项 · 累计命中 ${PurgePatches.totalHits()}",
                )
                ArrowPreference(
                    title = "全开",
                    onClick = {
                        off = emptySet()
                        PurgeStore.setAllPatches(context, true)
                        rev++
                    },
                )
                ArrowPreference(
                    title = "全关",
                    onClick = {
                        off = items.filter { it.type == "clean" }.map { it.id }.toSet()
                        PurgeStore.setAllPatches(context, false)
                        rev++
                    },
                )
            }
        }
        items.forEach { item ->
            if (item.type != "clean") return@forEach
            item(key = "patch_${item.id}") {
                Card {
                    SwitchPreference(
                        title = "#${item.id} ${item.name}",
                        summary = "${item.group} · ${PurgePatches.statusLabel(status.getOrElse(item.id) { 0 })}" +
                            (if (hits.getOrElse(item.id) { 0 } > 0) " · 命中 ${hits[item.id]}" else "") +
                            (if (item.desc.isNotBlank()) "\n${item.desc}" else ""),
                        checked = item.id !in off,
                        onCheckedChange = { toggle(item.id, it) },
                    )
                }
            }
        }
    }
}
