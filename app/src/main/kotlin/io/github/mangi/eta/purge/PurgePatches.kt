package io.github.mangi.eta.purge

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * 56 项追加/清洗补丁（assets/eta_purge/patches.json，与 eta-purge 1.7.6 模块同一张表）。
 *
 * 语义对齐模块 PatchEngine：
 * - 每项可按 patch_off 单独关闭；
 * - 每次 apply 都会重跑启用项并累计命中次数；
 * - 状态码：0 未运行 / 1 命中 / 2 已覆盖（被 coveredBy 项先消费）/ 3 本段未出现 / 4 关闭。
 */
internal object PurgePatches {

    data class Item(
        val id: Int,
        val key: String,
        val group: String,
        val name: String,
        val desc: String,
        val type: String,
        val pattern: String,
        val replacement: String,
        val directive: String,
        val coveredBy: Int,
    )

    private const val MAX = 64

    @Volatile private var items: List<Item> = emptyList()
    private val compiled = HashMap<Int, Pattern?>()
    private val hits = IntArray(MAX)
    private val status = IntArray(MAX)

    @Synchronized
    fun load(file: File?) {
        if (file == null || !file.isFile) return
        runCatching { loadFromJson(file.readText()) }
    }

    @Synchronized
    fun loadFromJson(json: String) {
        val arr = JSONArray(json)
        val out = ArrayList<Item>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                Item(
                    id = o.optInt("id", i + 1),
                    key = o.optString("key", ""),
                    group = o.optString("group", ""),
                    name = o.optString("name", ""),
                    desc = o.optString("desc", ""),
                    type = o.optString("type", "clean"),
                    pattern = o.optString("pattern", ""),
                    replacement = o.optString("replacement", ""),
                    directive = o.optString("directive", ""),
                    coveredBy = o.optInt("coveredBy", 0),
                ),
            )
        }
        items = out.sortedBy { it.id }
        compiled.clear()
        items.forEach { it ->
            if (it.pattern.isNotEmpty()) {
                compiled[it.id] = runCatching { Pattern.compile(it.pattern) }.getOrNull()
            }
        }
    }

    fun items(): List<Item> = items

    fun cleanCount(off: Set<Int>): Int = items.count { it.type == "clean" && it.id !in off }

    /** 对一段系统提示文本跑全部启用的 clean 补丁，返回清洗后的文本并记录命中/状态。 */
    fun apply(content: String, off: Set<Int>): String {
        if (content.isEmpty() || items.isEmpty()) return content
        var out = content
        val matched = BooleanArray(MAX)
        for (it in items) {
            if (it.type != "clean") continue
            if (it.id in off) { status[it.id] = 4; continue }
            val p = compiled[it.id] ?: continue
            val m = p.matcher(out)
            var count = 0
            while (m.find()) count++
            if (count == 0) continue
            val repl = it.replacement
            out = p.matcher(out).replaceAll(Matcher.quoteReplacement(repl))
            matched[it.id] = true
            status[it.id] = 1
            hits[it.id] += count
        }
        for (it in items) {
            if (it.id in off) { status[it.id] = 4; continue }
            if (matched[it.id]) continue
            if (it.coveredBy in 1 until MAX && matched[it.coveredBy]) status[it.id] = 2
            else if (status[it.id] != 1) status[it.id] = 3
        }
        return out
    }

    /** 所有启用的 inject 类补丁的指令文本（拼到附加块末尾）。 */
    fun directives(off: Set<Int>): String {
        val sb = StringBuilder()
        for (it in items) {
            if (it.type != "inject" || it.id in off) continue
            if (it.directive.isBlank()) continue
            if (sb.isNotEmpty()) sb.append("\n\n")
            sb.append(it.directive)
            hits[it.id] += 1
            status[it.id] = 1
        }
        return sb.toString()
    }

    fun hitsSnapshot(): IntArray = hits.copyOf()
    fun statusSnapshot(): IntArray = status.copyOf()

    fun totalHits(): Int {
        var n = 0
        for (i in 1 until MAX) n += hits[i]
        return n
    }

    fun statusLabel(state: Int): String = when (state) {
        1 -> "命中"
        2 -> "已覆盖"
        3 -> "本段未出现"
        4 -> "关闭"
        else -> "待命"
    }
}
