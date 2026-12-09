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
 * Purge 数据目录的读写门面。所有面板操作都走这里，保证落盘原子、读写一致。
 */
internal object PurgeStore {

    private const val DIR_NAME = "eta-purge"

    /** 面板可编辑的文本文件白名单，路径相对数据目录。 */
    val EDITABLE = listOf(
        "prompt-core.md",
        "messages.txt",
        "prefill.txt",
        "disclaimer.txt",
        "config.json",
    )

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

    // ---------------------------------------------------------------- 场景库

    data class Scene(val name: String, val chars: Int, val preview: String)

    fun scenes(context: Context): List<Scene> = runCatching {
        val sceneDir = File(dir(context), "scenes")
        if (!sceneDir.isDirectory) return emptyList()
        sceneDir.listFiles { f -> f.isFile && f.name.endsWith(".md") }
            ?.sortedBy { it.name }
            ?.map { f ->
                val text = runCatching { f.readText() }.getOrDefault("")
                Scene(
                    name = f.name,
                    chars = text.length,
                    preview = text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60).orEmpty(),
                )
            }
            ?: emptyList()
    }.getOrDefault(emptyList())

    fun readScene(context: Context, name: String): String = runCatching {
        File(File(dir(context), "scenes"), name).takeIf { it.isFile }?.readText()
    }.getOrNull().orEmpty()

    fun writeScene(context: Context, name: String, content: String): Boolean = runCatching {
        if (!name.endsWith(".md") || !safeRelative(name)) return false
        val sceneDir = File(dir(context), "scenes").apply { mkdirs() }
        atomicWrite(File(sceneDir, name), content)
        true
    }.getOrDefault(false)

    fun deleteScene(context: Context, name: String): Boolean = runCatching {
        File(File(dir(context), "scenes"), name).delete()
    }.getOrDefault(false)

    // ---------------------------------------------------------------- 状态

    data class RuntimeStatus(
        val installed: Boolean,
        val dir: String,
        val hostVersionName: String,
        val hostVersionCode: Long,
        val promptChars: Int,
        val sceneCount: Int,
        val sceneChars: Int,
        val injectCount: Int,
        val lastInjectAt: Long,
        val lastInjectBytes: Int,
        val lastInjectState: String,
        val lastMsgs: Int,
        val eventCount: Int,
        val eventTail: List<String>,
        val files: List<Pair<String, Long>>,
        val skeletonHasScenes: Boolean,
        val skeletonHasFallback: Boolean,
        val missingFiles: List<String>,
    )

    fun status(context: Context): RuntimeStatus {
        val d = dir(context)
        val info = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0)
        }.getOrNull()
        val core = readText(context, "prompt-core.md")
        val sceneList = scenes(context)
        val events = events(context)

        var injectCount = 0
        var lastAt = 0L
        var lastBytes = 0
        var lastState = "—"
        var lastMsgs = 0
        for (line in events) {
            val json = runCatching { JSONObject(line) }.getOrNull() ?: continue
            if (json.optString("state") == "injected") {
                injectCount++
                lastAt = json.optLong("ts", 0)
                val detail = json.optString("detail")
                Regex("len=(\\d+)").find(detail)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { lastBytes = it }
                Regex("msgs=(\\d+)").find(detail)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { lastMsgs = it }
                lastState = "已注入"
            }
        }

        val watched = listOf("prompt-core.md", "config.json", "messages.txt", "prefill.txt")
        val files = watched.map { name ->
            name to (File(d, name).takeIf { it.isFile }?.length() ?: -1L)
        }
        val missing = files.filter { it.second < 0 }.map { it.first }

        return RuntimeStatus(
            installed = d.isDirectory,
            dir = d.absolutePath,
            hostVersionName = info?.versionName.orEmpty(),
            hostVersionCode = info?.longVersionCode ?: 0L,
            promptChars = core.length,
            sceneCount = sceneList.size,
            sceneChars = sceneList.sumOf { it.chars },
            injectCount = injectCount,
            lastInjectAt = lastAt,
            lastInjectBytes = lastBytes,
            lastInjectState = lastState,
            lastMsgs = lastMsgs,
            eventCount = events.size,
            eventTail = events.takeLast(8).reversed(),
            files = files,
            skeletonHasScenes = core.contains("{{SCENES}}"),
            skeletonHasFallback = core.contains("兜底"),
            missingFiles = missing,
        )
    }

    fun events(context: Context): List<String> = runCatching {
        val f = file(context, "events.jsonl")
        if (!f.isFile) return emptyList()
        f.readLines().filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    // ---------------------------------------------------------------- 导出

    /** 打包诊断信息成 zip，返回文件路径。 */
    fun exportDiagnostics(context: Context): File? = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val outDir = File(
            android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS,
            ),
            "ETA-purge",
        ).apply { mkdirs() }
        val out = File(outDir, "ETA-purge-diag-$stamp.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
            val d = dir(context)
            for (name in listOf(
                "config.json", "prompt-core.md", "messages.txt", "prefill.txt",
                "disclaimer.txt", "status.json", "events.jsonl",
                "prompt-before.json", "prompt-after.json",
            )) {
                val f = File(d, name)
                if (f.isFile) put(name, f.readBytes())
            }
            val sceneDir = File(d, "scenes")
            sceneDir.listFiles()?.sortedBy { it.name }?.forEach { f ->
                if (f.isFile) put("scenes/${f.name}", f.readBytes())
            }
            put("SUMMARY.txt", status(context).renderSummary().toByteArray())
        }
        out
    }.getOrNull()

    fun RuntimeStatus.renderSummary(): String = buildString {
        appendLine("ETA-purge 内嵌体检 · PurgeRuntime")
        appendLine("宿主 Eta：$hostVersionName ($hostVersionCode)")
        appendLine("数据目录：$dir")
        appendLine("接线层：PurgeRuntime（同进程直调，无 Xposed）")
        appendLine()
        appendLine("骨架：$promptChars 字符 · 场景库 ${sceneCount} 个 / $sceneChars 字符")
        appendLine("骨架含 {{SCENES}} 占位符：${if (skeletonHasScenes) "是" else "否"}")
        appendLine("骨架含兜底段落：${if (skeletonHasFallback) "是" else "否"}")
        appendLine("注入次数：$injectCount · 最近注入 ${if (lastInjectAt > 0) formatTime(lastInjectAt) else "—"}")
        appendLine("最近注入：$lastInjectState · $lastInjectBytes 字符 · 消息 $lastMsgs 条")
        appendLine("事件流：$eventCount 条")
        if (missingFiles.isNotEmpty()) appendLine("缺失文件：${missingFiles.joinToString()}")
        appendLine()
        appendLine("文件：")
        files.forEach { (name, size) ->
            appendLine("  $name = ${if (size < 0) "缺失" else "$size 字节"}")
        }
    }

    // ---------------------------------------------------------------- 工具

    fun formatTime(ms: Long): String =
        SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(Date(ms))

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

    /** 只允许相对路径的简单文件名或 scenes 下一层文件。 */
    private fun safeRelative(name: String): Boolean {
        if (name.isEmpty() || name.startsWith("/") || name.contains("\\")) return false
        val parts = name.split("/")
        if (parts.any { it.isEmpty() || it == "." || it == ".." }) return false
        return parts.size <= 2 && (parts.size == 1 || parts[0] == "scenes")
    }
