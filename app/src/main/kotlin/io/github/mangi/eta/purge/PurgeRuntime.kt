package io.github.mangi.eta.purge

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * ETA-purge 内嵌版接线层（移植自内置包的混淆类 cv4 / xj0 / pj2 / o91 / lr1）。
 *
 * 设计要点：
 * - 不走 Xposed Hook，改在进程内直接调。
 * - 资产首次启动按 manifest.txt 解压到 filesDir/eta-purge/，之后每轮请求按 mtime 判断是否重读。
 * - 任何异常都静默回退原值，绝不影响正常对话。
 */
internal object PurgeRuntime {

    private const val TAG = "EtaPurge"
    private const val ASSET_ROOT = "eta_purge"
    private const val MIN_PROMPT_CHARS = 64
    private const val SCENES_PLACEHOLDER = "{{SCENES}}"
    private const val VERSION_MARK = "<!-- eta-purge:"

    /** 受监控的四个时间源文件。 */
    private val WATCHED = arrayOf("prompt-core.md", "prompt.md", "messages.txt", "config.json")

    @Volatile private var installed = false
    @Volatile private var dir: File? = null
    @Volatile private var cachedPrompt: String? = null
    @Volatile private var cachedStamps: LongArray? = null
    @Volatile private var lastNote: String? = null

    /** 面板保存后自增，强制下一次请求重读提示词。 */
    @Volatile private var revision: Int = 0

    fun invalidate() {
        revision++
        cachedPrompt = null
        cachedStamps = null
    }

    // ---------------------------------------------------------------- 安装

    @Synchronized
    fun install(context: Context) {
        if (installed) return
        try {
            val base = File(context.applicationContext.filesDir, "eta-purge")
            if (!base.isDirectory && !base.mkdirs()) {
                note("no-dir", base.absolutePath)
                return
            }
            dir = base
            val manifest = readAsset(context, "$ASSET_ROOT/manifest.txt")
            if (manifest == null) {
                note("no-manifest", "")
                return
            }
            var written = 0
            for (raw in manifest.split("\n")) {
                val entry = raw.trim()
                if (entry.isEmpty() || entry.startsWith("#")) continue
                val target = File(base, entry)
                // 只补齐缺失文件；用户编辑过的提示词与配置一律保留。
                if (target.isFile) continue
                val bytes = readAssetBytes(context, "$ASSET_ROOT/$entry") ?: continue
                if (writeIfChanged(target, bytes, entry)) written++
            }
            installed = true
            note("installed", "dir=${base.absolutePath} written=$written")
            writeStatus(context)
        } catch (t: Throwable) {
            Log.w(TAG, "install failed", t)
            note("install-failed", t.toString())
        }
    }

    private fun writeIfChanged(target: File, bytes: ByteArray, entry: String): Boolean {
        return try {
            if (target.isFile && target.length() == bytes.size.toLong()) {
                val existing = runCatching { target.readBytes() }.getOrNull()
                if (existing != null && existing.contentEquals(bytes)) return false
            }
            if (entry == "prompt-core.md" && target.isFile) {
                val old = runCatching { target.readText() }.getOrNull()
                if (old != null && old.contains(VERSION_MARK)) {
                    val stamp = java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US)
                        .format(java.util.Date(target.lastModified()))
                    runCatching {
                        target.copyTo(File(target.parentFile, "${target.name}.bak-$stamp"), overwrite = true)
                    }
                }
            }
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(target)) {
                target.writeBytes(bytes)
                tmp.delete()
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "write failed: $entry", t)
            false
        }
    }

    // ---------------------------------------------------------------- 开关

    /** 读配置。面板改了 config.json 后下一轮请求即生效。 */
    private fun config(): PurgeConfig? = runCatching {
        val d = dir ?: return null
        PurgeConfig.parse(File(d, "config.json"))
    }.getOrNull()

    fun masterEnabled(): Boolean = config()?.master ?: true
    fun injectEnabled(): Boolean = masterEnabled() && (config()?.inject ?: true)
    fun snapshotsEnabled(): Boolean = config()?.promptSnapshots ?: true
    fun longPressEntryEnabled(): Boolean = config()?.entryLongPress ?: true

    // ---------------------------------------------------------------- 提示词

    fun prompt(): String? {
        val d = dir ?: return null
        val stamps = stamps(d)
        val cached = cachedPrompt
        val cachedStamp = cachedStamps
        if (cached != null && cachedStamp != null && stamps.contentEquals(cachedStamp)) return cached
        return try {
            val core = File(d, "prompt-core.md").takeIf { it.isFile }?.readText()
                ?: File(d, "prompt.md").takeIf { it.isFile }?.readText()
                ?: return null
            if (core.length < MIN_PROMPT_CHARS) {
                note("short", "len=${core.length}")
                return null
            }
            val assembled = if (core.contains(SCENES_PLACEHOLDER)) {
                core.replace(SCENES_PLACEHOLDER, scenes(d))
            } else core
            cachedPrompt = assembled
            cachedStamps = stamps
            assembled
        } catch (t: Throwable) {
            Log.w(TAG, "prompt read failed", t)
            null
        }
    }

    private fun scenes(base: File): String {
        val sceneDir = File(base, "scenes")
        if (!sceneDir.isDirectory) return ""
        val names = runCatching {
            sceneDir.listFiles { f -> f.isFile && f.name.endsWith(".md") }
                ?.map { it.name }?.sorted() ?: emptyList()
        }.getOrDefault(emptyList())
        return buildString {
            for (name in names) {
                val text = runCatching { File(sceneDir, name).readText() }.getOrNull() ?: continue
                if (text.isBlank()) continue
                if (isNotEmpty()) append("\n\n")
                append(text.trim())
            }
        }
    }

    private fun stamps(base: File): LongArray {
        val out = LongArray(6)
        for (i in WATCHED.indices) {
            val f = File(base, WATCHED[i])
            out[i] = if (f.exists()) f.lastModified() else 0L
        }
        val sceneDir = File(base, "scenes")
        out[4] = if (sceneDir.isDirectory) {
            runCatching { sceneDir.listFiles()?.maxOfOrNull { it.lastModified() } ?: 0L }.getOrDefault(0L)
        } else 0L
        out[5] = base.lastModified()
        return out
    }

    // ---------------------------------------------------------------- 注入

    fun injectChatCompletions(source: JSONArray): JSONArray {
        if (!injectEnabled()) return source
        return try {
            val text = prompt() ?: return source
            val first = source.optJSONObject(0)
            if (first != null && first.optString("role") == "system" &&
                first.optString("content").contains(VERSION_MARK)
            ) {
                note("skip-idempotent", "len=${text.length}")
                return source
            }
            if (snapshotsEnabled()) snapshot("before", source.toString())
            val out = JSONArray()
            out.put(JSONObject().put("role", "system").put("content", text))
            for (i in 0 until source.length()) out.put(source.opt(i))
            if (snapshotsEnabled()) snapshot("after", out.toString())
            note("injected", "len=${text.length} msgs=${out.length()}")
            out
        } catch (t: Throwable) {
            Log.w(TAG, "inject failed", t)
            source
        }
    }

    fun injectInstructions(existing: String): String {
        if (!injectEnabled()) return existing
        return try {
            val text = prompt() ?: return existing
            if (existing.contains(VERSION_MARK) || text.isBlank()) return existing
            if (existing.isBlank()) text else "$text\n\n$existing"
        } catch (t: Throwable) {
            Log.w(TAG, "inject instructions failed", t)
            existing
        }
    }

    // ---------------------------------------------------------------- 诊断

    private fun snapshot(stage: String, body: String) {
        runCatching { dir?.let { File(it, "prompt-$stage.json").writeText(body) } }
    }

    private fun note(state: String, detail: String) {
        val line = """{"ts":${System.currentTimeMillis()},"state":"$state","layer":"PurgeRuntime","detail":"${detail.replace("\"", "'")}"}"""
        if (line == lastNote) return
        lastNote = line
        runCatching { dir?.let { File(it, "events.jsonl").appendText(line + "\n") } }
    }

    fun writeStatus(context: Context) {
        runCatching {
            val d = dir ?: return
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val json = JSONObject()
                .put("state", if (installed) "installed" else "not-installed")
                .put("dir", d.absolutePath)
                .put("layer", "PurgeRuntime")
                .put("hostVersionName", info.versionName)
                .put("hostVersionCode", info.longVersionCode)
                .put("master", masterEnabled())
                .put("inject", injectEnabled())
                .put("promptChars", prompt()?.length ?: 0)
                .put("updatedAt", System.currentTimeMillis())
            File(d, "status.json").writeText(json.toString(2))
        }
    }

    private fun readAssetBytes(context: Context, path: String): ByteArray? = runCatching {
        context.assets.open(path).use { it.readBytes() }
    }.getOrNull()

    private fun readAsset(context: Context, path: String): String? =
        readAssetBytes(context, path)?.toString(Charsets.UTF_8)
}
