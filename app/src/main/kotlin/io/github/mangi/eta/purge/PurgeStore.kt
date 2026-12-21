package io.github.mangi.eta.purge

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * 破甲 v2 数据目录门面（对齐 eta-purge 1.7.6 模块的数据布局）：
 * files/eta-purge/
 *   config.json          配置（字段名同模块）
 *   default-prompt.txt   默认注入稿（37KB 宿主规则复刻稿）
 *   patches.json         56 项注入/清洗补丁
 *   rules/ scenes/       规则方案与场景库
 *   events.jsonl status.json prompt-before/after.json
 */
internal object PurgeStore {

    private const val DIR_NAME = "eta-purge"

    val EDITABLE = listOf("default-prompt.txt", "rules_text", "boost_text", "rewrites_json")

    fun dir(context: Context): File = File(context.applicationContext.filesDir, DIR_NAME)

    fun file(context: Context, name: String): File = File(dir(context), name)

    fun exists(context: Context): Boolean = dir(context).isDirectory

    // ---------------------------------------------------------------- 配置

    fun loadConfig(context: Context): PurgeConfig =
        PurgeConfig.parse(file(context, "config.json"))

    /** 写回 config.json，保留未知字段。 */
    fun saveConfig(context: Context, config: PurgeConfig): Boolean = runCatching {
        val target = file(context, "config.json")
        val merged = runCatching {
            if (target.isFile) JSONObject(target.readText()) else JSONObject()
        }.getOrDefault(JSONObject())
        val fresh = config.toJson()
        for (key in fresh.keys()) merged.put(key, fresh.get(key))
        atomicWrite(target, merged.toString(2))
        true
    }.getOrDefault(false)

    // ---------------------------------------------------------------- 文本

    fun readText(context: Context, name: String): String =
        runCatching { file(context, name).takeIf { it.isFile }?.readText() }.getOrNull().orEmpty()

    fun writeText(context: Context, name: String, content: String): Boolean = runCatching {
        if (!safeRelative(name) || name !in EDITABLE) return false
        atomicWrite(file(context, name), content)
        true
    }.getOrDefault(false)

    /** 恢复某个文件为内置资产版本。 */
    fun resetToAsset(context: Context, name: String): Boolean = runCatching {
        if (!safeRelative(name)) return false
        val bytes = context.assets.open("eta_purge/$name").use { it.readBytes() }
        atomicWrite(file(context, name), bytes)
        true
    }.getOrDefault(false)

    // ---------------------------------------------------------------- 补丁

    fun patchOff(context: Context): Set<Int> = loadConfig(context).patchOffSet()

    fun setPatchEnabled(context: Context, id: Int, enabled: Boolean): Boolean {
        val cfg = loadConfig(context)
        val next = cfg.patchOffSet().let { if (enabled) it - id else it + id }
        return saveConfig(context, cfg.copy(patchOff = next.sorted().joinToString(",")))
    }

    fun setAllPatches(context: Context, enabled: Boolean): Boolean {
        val cfg = loadConfig(context)
        val ids = PurgePatches.items().filter { it.type == "clean" }.map { it.id }
        val next = if (enabled) emptySet() else ids.toSet()
        return saveConfig(context, cfg.copy(patchOff = next.sorted().joinToString(",")))
    }

    // ---------------------------------------------------------------- 规则库

    data class Rule(val id: String, val chars: Int, val preview: String, val active: Boolean)

    private fun rulesDir(context: Context): File = File(dir(context), "rules")

    fun rules(context: Context): List<Rule> = runCatching {
        val d = rulesDir(context)
        if (!d.isDirectory) return emptyList()
        d.listFiles { f -> f.isFile && f.name.endsWith(".md") }
            ?.sortedBy { it.name }
            ?.map { f ->
                val text = runCatching { f.readText() }.getOrDefault("")
                Rule(
                    id = f.name.removeSuffix(".md"),
                    chars = text.length,
                    preview = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60).orEmpty(),
                    active = false,
                )
            } ?: emptyList()
    }.getOrDefault(emptyList())

    fun readRule(context: Context, id: String): String = runCatching {
        File(rulesDir(context), "$id.md").takeIf { it.isFile }?.readText()
    }.getOrNull().orEmpty()

    fun writeRule(context: Context, id: String, content: String): Boolean = runCatching {
        if (!safeRuleId(id)) return false
        val d = rulesDir(context).apply { mkdirs() }
        atomicWrite(File(d, "$id.md"), content)
        true
    }.getOrDefault(false)

    // ---------------------------------------------------------------- 状态

    data class RuntimeStatus(
        val installed: Boolean,
        val dir: String,
        val hostVersionName: String,
        val hostVersionCode: Long,
        val promptChars: Int,
        val injectChars: Int,
        val injectCount: Int,
        val lastInjectAt: Long,
        val lastInjectState: String,
        val eventCount: Int,
        val eventTail: List<String>,
        val patchTotal: Int,
        val patchHits: Int,
        val activeCount: Int,
    )

    fun status(context: Context): RuntimeStatus {
        val d = dir(context)
        val info = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val events = events(context)
        var injectCount = 0
        var lastAt = 0L
        var lastState = "—"
        for (line in events) {
            val json = runCatching { JSONObject(line) }.getOrNull() ?: continue
            val state = json.optString("state")
            if (state == "injected") {
                injectCount++
                lastAt = json.optLong("ts", 0)
                lastState = json.optString("detail")
            }
        }
        return RuntimeStatus(
            installed = d.isDirectory,
            dir = d.absolutePath,
            hostVersionName = info?.versionName.orEmpty(),
            hostVersionCode = info?.longVersionCode ?: 0L,
            promptChars = PurgeRuntime.prompt()?.length ?: 0,
            injectChars = PurgeRuntime.buildInjection().length,
            injectCount = injectCount,
            lastInjectAt = lastAt,
            lastInjectState = lastState,
            eventCount = events.size,
            eventTail = events.takeLast(8).reversed(),
            patchTotal = PurgePatches.items().count { it.type == "clean" },
            patchHits = PurgePatches.totalHits(),
            activeCount = PurgePatches.cleanCount(loadConfig(context).patchOffSet()),
        )
    }

    fun events(context: Context): List<String> = runCatching {
        val f = file(context, "events.jsonl")
        if (!f.isFile) return emptyList()
        f.readLines().filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    // ---------------------------------------------------------------- 导出

    fun exportDiagnostics(context: Context): File? = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outDir = File(
            android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS,
            ),
            "破甲",
        ).apply { mkdirs() }
        val out = File(outDir, "pojia-diag-$stamp.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            val d = dir(context)
            for (name in listOf(
                "config.json", "default-prompt.txt", "patches.json", "status.json",
                "events.jsonl", "prompt-before.json", "prompt-after.json",
            )) {
                val f = File(d, name)
                if (f.isFile) put(name, f.readBytes())
            }
            put("SUMMARY.txt", status(context).renderSummary().toByteArray())
        }
        out
    }.getOrNull()

    fun RuntimeStatus.renderSummary(): String = buildString {
        appendLine("破甲 v2 体检 · PurgeRuntime")
        appendLine("宿主 Eta：$hostVersionName ($hostVersionCode)")
        appendLine("数据目录：$dir")
        appendLine("注入稿：$promptChars 字符 · 实际注入块 $injectChars 字符")
        appendLine("清洗补丁：$patchTotal 项 · 启用 $activeCount · 累计命中 $patchHits")
        appendLine("注入次数：$injectCount · 最近 ${if (lastInjectAt > 0) formatTime(lastInjectAt) else "—"} · $lastInjectState")
        appendLine("事件流：$eventCount 条")
    }

    // ---------------------------------------------------------------- 工具

    fun formatTime(ms: Long): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(ms))

    private fun safeRuleId(id: String): Boolean {
        if (id.isBlank() || id.length > 64) return false
        if (id.startsWith(".")) return false
        return id.all { it.isLetterOrDigit() || it in "._-" }
    }

    private fun safeRelative(name: String): Boolean {
        if (name.isEmpty() || name.startsWith("/") || name.contains("\\")) return false
        val parts = name.split("/")
        if (parts.any { it.isEmpty() || it == "." || it == ".." }) return false
        return parts.size <= 2 && (parts.size == 1 || parts[0] == "scenes")
    }

    private fun atomicWrite(target: File, content: String) =
        atomicWrite(target, content.toByteArray(Charsets.UTF_8))

    private fun atomicWrite(target: File, bytes: ByteArray) {
        target.parentFile?.mkdirs()
        val tmp = File(target.parentFile, "${target.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(target)) {
            target.writeBytes(bytes)
            tmp.delete()
        }
    }
}
