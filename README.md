# Eta Flat 增强版

分支 `main`，当前版本 **4.7.9**（versionCode 2026122107），包名 `io.github.mangi.eta.coexist`（共存版）。

本分支 = Eta Flat 4.7.8 + All In 网关 1.3.14-test (Build 291) + 提示词增强 v2 + 虚拟屏会话结束保留改造。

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
git clone https://github.com/Bxdj99/Eta-Flat-PurgeV2.git eta-flat
cd eta-flat
./scripts/build-inline.sh :app:assembleCoexist     # 首次会联网拉依赖
```

脚本会先自动执行 `scripts/sync_mirrors.py`：拉三个镜像仓库（Bxdj99/eta-flat、Bxdj99/All-in、Bxdj99/eta-purge），
有新提交就做三方合并并自动提交，再开始编译；镜像没更新时几秒就过。`SKIP_SYNC=1 ./scripts/build-inline.sh ...` 可跳过同步。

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
pm install -r -d /data/local/tmp/eta-install-479.apk     # -d 允许版本回退
```

**装之前必做**：备份并重置 `files/eta-purge/config.json`（若残留 `master:false`，新包会完全不生效）。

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

- 只有 `injected` 无 `build` 前缀 = 请求级兜底在工作（构建期被跳过）
- 完全没有 `injected` → 查 `config.json` 的 `master` / `prompt_inject`；`events.jsonl` 为空 → 查 `log_enabled`
- `prompt-after.json` 不更新属正常（构建期注入路径下请求级幂等，不写快照）

---

## 五、代码结构

| 内容 | 路径 |
|---|---|
| 宿主本体 | `app/src/main/kotlin/io/github/mangi/eta/` |
| All In 网关 | `app/src/main/java/com/gaeul/allin/` |
| 提示词增强 v2 | `app/src/main/kotlin/io/github/mangi/eta/purge/`、`ui/screens/purge/`、`assets/eta_purge/` |
| 虚拟屏保留 | `agent/virtualdisplay/VirtualDisplayTuning.kt` 等 |

### 提示词增强 v2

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

## 六、更新与合并上游（自动）

### 上游地址（三个镜像仓库）

| 项目 | 地址 |
|---|---|
| Eta Flat | `https://github.com/Bxdj99/eta-flat`（分支 `main`） |
| All In | `https://github.com/Bxdj99/All-in`（分支 `main`） |
| eta-purge | `https://github.com/Bxdj99/eta-purge`（分支 `main`） |

**每次 `./scripts/build-inline.sh` 都会先调用 `scripts/sync_mirrors.py`**：
1. `git fetch` 三个镜像的 `main`，与 `.mirror-state.json` 里记录的「上次同步的 commit」对比；
2. 有新提交 → 以旧提交为基线做三方合并（规则见下）；无新提交直接返回；
3. 有改动时自动 `git add -A` + `git commit`（`sync: 镜像同步 ...`），再开始编译。

手动跑：`python3 scripts/sync_mirrors.py`（加 `--dry` 只看有没有新提交，不改文件）。

合并规则（写死在脚本里）：

| 组件 | 范围 | 冲突处理 |
|---|---|---|
| eta-flat | 全仓 | 已知文件（README、strings*.xml、SettingsScreen、AgentAppRoot/AppShell、AppRoute、EtaApp、AgentLoop、AgentPromptBuilder）冲突块取 **ours**；`app/build.gradle.kts` 冲突取 **theirs**（拿上游新依赖）再抄回 ours 的 versionCode/versionName；我们主动删过的文件（AppUpdateManager/Checker/Dialog 及其测试）不复活 |
| all-in | `app/src/main/java/com/gaeul/allin/`、`app/src/main/java/fi/`、`app/src/main/assets/` | 提交里冲突取 **ours**；`AI_NEVER` 名单里的 14 个保活/自更新类即使上游还有也不取；上游新增文件照收 |
| eta-purge | `assets/patches.json`、`assets/default_prompt.txt` → `assets/eta_purge/` | 直接覆盖 |

> 同步完如果编译报错（上游改了被我们 patch 过的方法签名之类），按报错手工修，修完提交即可；`.mirror-state.json` 已经记下新镜像 commit，下次不会重复合。

### 手动方式（应急，可选）

```bash
git remote add origin https://github.com/Bxdj99/eta-flat.git
```

```bash
git checkout main
git fetch origin --tags
git log --oneline origin/main -5     # 看上游最新到哪了

# 合并（二选一）
git merge origin/main --no-edit
# 或按某个 tag 合：git merge v4.7.0 --no-edit
```

有冲突时：

```bash
git status                        # 列出冲突文件
# 逐个打开文件，保留两边需要的部分，删掉 <<<<<<< ======= >>>>>>> 标记
git add <冲突文件>
git merge --continue
```

冲突高发文件（都是我们改过的地方，冲突时**保留我们的改动**，上游新内容另加）：

| 文件 | 保留什么 |
|---|---|
| `EtaApp.kt` | `PurgeRuntime.install(this)` + `EmbeddedGateway.startGateway` |
| `AgentPromptBuilder.kt` | `PurgeRuntime.augmentSystemMessages(buildList{…})` 包住整个返回值 |
| `OpenAiRequestMessages.kt` | `PurgeRuntime.injectChatCompletions` / `injectInstructions` 两处调用 |
| `AnthropicMessagesRequest.kt`、`Gemini*Request.kt`(3 个) | `PurgeRuntime.injectInstructions` + `allowsPurpose` 条件 |
| `AgentLoop.kt` | 拒答重试、空回复重试、OUTPUT_LIMIT 续写、`guardBypassEnabled` |
| `AgentContextSession.kt` | `compactionGuardEnabled` 分支 |
| `AgentRuntimePolicy.kt` | `permissionRelaxEnabled` 分支 |
| `AgentAppRoot.kt` / `AgentAppShell.kt` / `AppRoute.kt` | 4 个 purge 路由 + 长按入口 |
| `SettingsScreen.kt` / `Prefs.kt` | 虚拟屏保留时间下拉 + `getAgentInt/setAgentInt` |
| `AndroidManifest.xml` | All In 组件 |
| `strings.xml` | `purge_*` 字符串 |
| `VirtualDisplayTuning.kt` 等 | 虚拟屏宽限保留（新文件，冲突取 ours） |

合并后逐项核对（缺了就从 `git show f5554896^` 或 diff 里捞回来）：

1. `git grep -n "PurgeRuntime\."` 应命中：`AgentPromptBuilder` / `OpenAiRequestMessages` / `AnthropicMessagesRequest` / `Gemini*Request`(3) / `AgentLoop` / `AgentAppShell` / `EtaApp`
2. `AgentPromptBuilder.buildSystemMessages` 签名变了 → 重包 `PurgeRuntime.augmentSystemMessages(buildList{…})`
3. `AgentLoop` 重试块 → `refusalRetryEnabled` / `continueRetryEnabled` / `isRefusalResponse` / `refusalProbeText` / `guardBypassEnabled`
4. `AgentRuntimePolicy.permissions` → `permissionRelaxEnabled` 分支
5. `AgentContextSession.compact` → `compactionGuardEnabled` 分支（`if (!final) throw failure` 前 `return`）
6. 别覆盖 `purge/` 目录
7. 保留用户补丁（见下）
8. 升 `app/build.gradle.kts` 的 `versionCode` / `versionName` → 编译 → 验证

### 用户补丁（同步上游必留）

| 补丁 | 位置 |
|---|---|
| All In 包名通用化 | `com/gaeul/allin/MainActivity.java`：`getPackageName()` |
| 删除 All In 自更新 | `assets/dashboard.html`、`MainActivity.java` 的 `checkAppUpdate` 等桥接；保留 `configureBackgroundKeepAlive`（带 `@JavascriptInterface`） |
| 删除 All In 保活体系 | 14 个类 + `GatewayService/GatewayServer/PermissionCenter/MainActivity` 引用；保留 `token-maintenance`、`allin-checkin` |
| 虚拟屏会话结束不拆屏 + 胶囊小窗 | `VirtualDisplayTuning.kt`、`VirtualDisplayController.kt`、`AgentRuntimeService.kt`、`AgentRuntimeOverlayHost.kt`、`Prefs.kt`、`SettingsScreen.kt` |
| 定时任务终端修复 | `AgentLoop` 等（提交 `92803598`） |
| 启动自动拉起网关 | `EtaApp.kt`、`gateway/EmbeddedGateway.kt` |
| 提示词增强 v2 | `purge/*`、`ui/screens/purge/*`、`assets/eta_purge/` |

### 同步 All In 上游

```bash
git clone https://github.com/Bxdj99/All-in.git allin-new
rm -rf app/src/main/java/com/gaeul app/src/main/java/fi
cp -a allin-new/app/src/main/java/com/gaeul app/src/main/java/
cp -a allin-new/app/src/main/java/fi app/src/main/java/
cp -a allin-new/app/src/main/assets/. app/src/main/assets/
```

覆盖后重打上表补丁 → 编译 → 验证。

### 推送

大历史一次推会 408 超时。分批推：

```bash
for C in $(git rev-list --reverse origin/main..main | awk 'NR%25==0'); do
  git push <url> "$C:refs/heads/main"
done
```

---

## 七、踩过的坑

1. `config.json` 残留 `master:false` → 新包完全不生效，装前重置
2. 字段名必须 snake_case（写错被忽略，落默认值）
3. `prompt_text` 有缓存 → 面板保存会 `invalidate()`，手改文件需改 mtime
4. 新增补丁表要在 `install()` 里 `PurgePatches.load(...)`，否则 0 项
5. `augmentSystemMessages` 必须包住 `buildSystemMessages` 整个返回值
6. 中文是字符数：37204 B ≈ 33390 字符
7. `events.jsonl` 可清空，无害
8. 拒答识别 `isRefusalResponse` 有 900 字上限，长拒答不会被判为拒答
