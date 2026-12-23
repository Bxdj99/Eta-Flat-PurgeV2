# Eta all

当前版本 **4.7.10**（versionCode 2026122203），包名 `io.github.mangi.eta.coexist`（共存版）。

---

## 一、环境

| 项 | 版本 |
|---|---|
| JDK | **25**（必须） |
| Android SDK | platform **android-37**、build-tools **37.x** |
| Gradle | 9.9.2（仓库自带 wrapper） |
| ABI | 仅 arm64-v8a（so 预编译，无需 NDK） |

---

## 二、编译

```bash
git clone https://github.com/Bxdj99/Eta-Flat-PurgeV2.git eta-all
cd eta-all
./scripts/build-inline.sh :app:assembleCoexist
```

脚本会先自动拉取最新源码（有新改动会合并提交），再开始编译；`SKIP_SYNC=1 ./scripts/build-inline.sh ...` 可跳过更新。

脚本会自动探测 JDK / SDK；也可手动指定：

```bash
export JAVA_HOME=/你的/jdk-25
export ANDROID_HOME=/你的/Android/Sdk
```

产物：`app/build/outputs/apk/coexist/Eta-v4.7.10-coexist.apk`

变体：

| 命令 | 包名 |
|---|---|
| `:app:assembleCoexist` | `io.github.mangi.eta.coexist`（推荐，与官方版共存） |
| `:app:assembleRelease` | `io.github.mangi.eta` |
| `:app:assembleDebug` | `io.github.mangi.eta.dev` |

### 签名（可选）

不配签名也能出包（回退 debug 签名）。要正式签名，二选一：

```properties
# 仓库根目录 keystore.properties（已被 .gitignore 忽略）
storeFile=/绝对路径/your.jks
storePassword=xxxx
keyAlias=xxxx
keyPassword=xxxx
```

```bash
export ETA_RELEASE_STORE_FILE=/绝对路径/your.jks
export ETA_RELEASE_STORE_PASSWORD=xxxx
export ETA_RELEASE_KEY_ALIAS=xxxx
export ETA_RELEASE_KEY_PASSWORD=xxxx
```

### 常见报错

| 现象 | 处理 |
|---|---|
| `Unsupported class file major version` | JDK 不是 25，改 `JAVA_HOME` |
| `Failed to find target with hash string 'android-37'` | sdkmanager 装 `platforms;android-37`、`build-tools;37.0.0` |
| `SDK location not found` | 缺 `local.properties` 或 `ANDROID_HOME` |
| 首次构建卡住 | 需要联网拉依赖（AGP / Kotlin / AndroidX） |

---

## 三、安装

```bash
pm install -r -d /data/local/tmp/eta-install-4710.apk
```

装之前：备份并重置 `files/eta-purge/config.json`（残留 `master:false` 会让新包不生效）。

---

## 四、验证

```bash
python3 -c "
import json,time
p='/data/data/io.github.mangi.eta.coexist/files/eta-purge/events.jsonl'
for l in open(p).read().splitlines()[-6:]:
    o=json.loads(l); print(time.strftime('%H:%M:%S',time.localtime(o['ts']/1000)),o['state'],o.get('detail','')[:120])
"
```

正常输出：`installed … patches=56` → `injected build len=33640 msgs=…`（每轮一条）。

- 只有 `injected` 无 `build` 前缀 = 请求级兜底在工作
- 完全没有 `injected` → 查 `config.json` 的 `master` / `prompt_inject`；`events.jsonl` 为空 → 查 `log_enabled`
- `prompt-after.json` 不更新属正常

---

## 五、代码结构

| 内容 | 路径 |
|---|---|
| 宿主本体 | `app/src/main/kotlin/io/github/mangi/eta/` |
| All In 网关 | `app/src/main/java/com/gaeul/allin/` |
| 提示词增强 | `app/src/main/kotlin/io/github/mangi/eta/purge/`、`ui/screens/purge/`、`assets/eta_purge/` |
| 虚拟屏保留 | `agent/virtualdisplay/VirtualDisplayTuning.kt` 等 |

### 提示词增强

| 能力 | 位置 |
|---|---|
| 构建期注入（末尾追加独立 system 消息） | `purge/PurgeRuntime.kt` → `augmentSystemMessages` |
| 请求级兜底（OpenAI / Anthropic / Gemini / Responses） | `injectChatCompletions` / `injectInstructions` |
| 56 项注入/清洗补丁（逐项开关） | `purge/PurgePatches.kt`，数据 `assets/eta_purge/patches.json` |
| 默认注入稿 37204 B | `assets/eta_purge/default-prompt.txt` |
| 响应重试 / 续写 | `agent/model/AgentLoop.kt` |
| 压缩保护 | `agent/model/AgentContextSession.kt` |
| 权限放宽 | `agent/runtime/AgentRuntimePolicy.kt` |
| 面板 / 补丁页 / 状态页 / 编辑页 | `ui/screens/purge/` |

配置：`files/eta-purge/config.json`，字段 `master prompt_inject prompt_text rules_text scope_roleplay identity_strip rewrites_json boost_enabled boost_text refusal_retry continue_retry prefill_guidance compaction_guard subagent_depth_enabled permission_relax log_enabled inject_all_purposes patch_off guardBypass entryLongPress promptSnapshots`。

数据目录：`config.json / default-prompt.txt / patches.json / status.json / events.jsonl / prompt-before.json / prompt-after.json`。

`subagent_depth_enabled` 不可用（release 守卫被 R8 内联，面板灰掉）。

---

## 六、更新

```bash
./scripts/build-inline.sh :app:assembleCoexist     # 编译前自动更新源码
python3 scripts/sync_mirrors.py                     # 只更新不编译（--dry 只看）
```

已内置的修改（合并时保留，别冲掉）：

| 修改 | 位置 |
|---|---|
| 定时任务终端修复 | `AgentModelClient.kt`：`terminalTools: Boolean = true` |
| All In 包名通用化 | `com/gaeul/allin/MainActivity.java`：`getPackageName()` |
| 删除 All In 自更新 | `dashboard.html`、`MainActivity.java` 的 `checkAppUpdate` 等桥接；保留 `configureBackgroundKeepAlive` |
| 删除 All In 保活体系 | 14 个类 + 引用；保留 `token-maintenance`、`allin-checkin` |
| 虚拟屏会话结束不拆屏 + 胶囊小窗 | `VirtualDisplayTuning.kt`、`VirtualDisplayController.kt`、`AgentRuntimeService.kt`、`AgentRuntimeOverlayHost.kt`、`Prefs.kt`、`SettingsScreen.kt` |
| 启动自动拉起网关 | `EtaApp.kt`、`gateway/EmbeddedGateway.kt` |
| 提示词增强 | `purge/*`、`ui/screens/purge/*`、`assets/eta_purge/` |

每次编译后核对：

1. `git grep -n "PurgeRuntime\."` 应命中 `AgentPromptBuilder` / `OpenAiRequestMessages` / `AnthropicMessagesRequest` / `Gemini*Request`(3) / `AgentLoop` / `AgentAppShell` / `EtaApp`
2. `AgentPromptBuilder.buildSystemMessages` 签名变了 → 重包 `PurgeRuntime.augmentSystemMessages(buildList{…})`
3. `AgentLoop` 重试块 → `refusalRetryEnabled` / `continueRetryEnabled` / `isRefusalResponse` / `refusalProbeText` / `guardBypassEnabled`
4. `AgentRuntimePolicy.permissions` → `permissionRelaxEnabled` 分支
5. `AgentContextSession.compact` → `compactionGuardEnabled` 分支
6. 升 `app/build.gradle.kts` 的 `versionCode` / `versionName` → 编译 → 验证

---

## 七、踩过的坑

1. `config.json` 残留 `master:false` → 新包不生效，装前重置
2. 字段名必须 snake_case
3. `prompt_text` 有缓存 → 面板保存会 `invalidate()`，手改文件需改 mtime
4. 新增补丁表要在 `install()` 里 `PurgePatches.load(...)`
5. `augmentSystemMessages` 必须包住 `buildSystemMessages` 整个返回值
6. 中文是字符数：37204 B ≈ 33390 字符
7. `events.jsonl` 可清空
8. 拒答识别 `isRefusalResponse` 有 900 字上限
