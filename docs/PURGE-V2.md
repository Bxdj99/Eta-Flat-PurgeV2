# 破甲 v2（内嵌 eta-purge 1.7.6 完整语义）— 主分支说明与操作手册

> 最后更新：2026-12-22（Eta 4.7.8-coexist / versionCode 2026122106）
> 本文是**这个仓库唯一主分支**的手册。旧的「内嵌破甲 4.7.7」分支已废弃删除。

## 0. 一句话

这个仓库 = **上游 Eta Flat + 内嵌 All In + 用户修补补丁 + 破甲 v2（把 LSPosed 模块 eta-purge 1.7.6 的全部能力改成进程内直调）**。
产物是 `Eta-v4.7.8-coexist.apk`，把它装上就是完整成品；不需要装 LSPosed 模块 `io.github.etapurge`（装了会双注入，见 §7）。

## 1. 仓库 / 分支 / remote

| 项 | 值 |
|---|---|
| 本仓库（全天候主仓库） | `https://github.com/Bxdj99/Eta-Flat-PurgeV2`（私有） |
| 主分支 | `main`（**破甲 v2**，当前 HEAD = 4.7.8 / 2026122106） |
| 宿主上游 | `https://github.com/ZhengNan-dev/eta-flat`（remote=`origin`） |
| All In 上游 | `https://github.com/xunianooo/All-in` Releases 的 `*-src.zip` |
| 旧仓库（含旧 4.7.7 分支，已废弃） | `Bxdj99/Eta-Flat-Allin-Purge`、旧分支 `feat/chat-flat-rich-ui` |
| 破甲 LSPosed 模块（对照物，非必需） | `https://github.com/Bxdj99/eta-purge-coexist`（`io.github.etapurge` 1.7.6-coexist） |
| 本地工作目录 | `/workspace/eta-flat`（Linux 环境；Android 端 `/data/local/tmp/eta/eta-flat` 不可用，构建只在 Linux chroot 跑） |
| 完整手册 | `docs/PURGE-V2.md`（本文件）、`docs/INLINE-PORT.md`（All In / 宿主内嵌旧手册，部分仍适用） |
| 补丁包 | `docs/patches/purge-v2-from-4.7.7.patch`（一个文件=全部 v2 改动，可 `git apply`） |

## 2. 版本 / 产物

| 项 | 值 |
|---|---|
| 版本名/号 | `4.7.8` / `2026122106`（`app/build.gradle.kts` 83-84 行） |
| 产物 | `app/build/outputs/apk/coexist/Eta-v4.7.8-coexist.apk`（~14.9 MB） |
| 安装包副本 | `/data/local/tmp/eta-install-478.apk`、`/storage/emulated/0/Download/Eta-v4.7.8-coexist.apk` |
| 包名 | `io.github.mangi.eta.coexist`（coexist 变体，与正式版并存） |
| 签名 | `/workspace/fix153/eta-fix.keystore`（keystore 口令 etafix123；别名 etafix） |

**发版铁律**：每次改完必须把 `app/build.gradle.kts` 的 `versionCode` / `versionName` 各 +1（日期编码 yyyyMMdd+两位序号），否则覆盖安装会被拒 / 版本号对不上。

## 3. 破甲 v2 做了什么（对照 eta-purge 模块）

v2 是把 **eta-purge 1.7.6 LSPosed 模块的能力全部搬进 Eta 进程内**，不是旧内嵌版（4.7.1–4.7.7）的修补：

| 模块能力（Java Hook） | 内嵌 v2 实现（Kotlin 直调） | 文件 |
|---|---|---|
| `PromptHook`（buildSystemMessages 出口追加独立 system 消息） | `augmentSystemMessages()`：剥身份 → 末尾追加独立 `AgentMessage.System(注入块)` | `purge/PurgeRuntime.kt` |
| `RequestInject`（请求级兜底，插到最后一条 system 之后） | `injectChatCompletions()`（OpenAI 系）+ `injectInstructions()`（Anthropic/Gemini/Responses） | 同上 |
| `PatchEngine` + `patches.json`（56 项：55 clean + 1 inject） | `PurgePatches`：原样用模块 `patches.json`，`patch_off` 逐项开关，状态 1命中/2已覆盖/3本段未出现/4关闭/0待命 | `purge/PurgePatches.kt` |
| 默认提示词 37KB 宿主规则复刻稿 | `assets/eta_purge/default-prompt.txt`（37204 B）→ 首次启动解到 `files/eta-purge/default-prompt.txt`；`prompt_text` 可覆盖 | asset |
| 注入块结构：默认稿 + `<purge_rules>` + boost + 注入指令 + `<purge_override>` | `buildInjection()` 按同顺序拼 | `PurgeRuntime.kt` |
| `RetryHook`（拒答 / 空回复重试） | `AgentLoop.kt`：拒答（文本 `isRefusalResponse`，上限 5 次）；`CONTENT_FILTER` / 空响应自动重发（上限 2）；`OUTPUT_LIMIT` 自动续写（上限 2） | `AgentLoop.kt` |
| `CompactionHook` | `AgentContextSession.compact()` catch 块：`compactionGuardEnabled()` 时吞异常（非 final 且非取消） | `AgentContextSession.kt` |
| `PermissionHook` | `AgentRuntimePolicy.permissions()`：`permissionRelaxEnabled()` 时 Permissions 全置 true（virtualDisplay 也 true） | `AgentRuntimePolicy.kt` |
| `SubagentHook` | **不可用**（4.7.7 release 里守卫被 R8 内联，panel 里灰掉） | — |
| WebUI 集成页 | Compose 面板 `PurgePanelScreen`：总开关/注入/角色会话/全用途/身份剥离/boost/重试/压缩保护/权限放宽/日志/守卫旁路/长按入口/快照 | `ui/screens/purge/PurgePanelScreen.kt` |
| WebUI 清洗 56 页 | `PurgePatchesScreen`：全开/全关 + 56 项逐条开关 + 命中/状态 | `ui/screens/purge/PurgePatchesScreen.kt` |
| WebUI 状态页 | `PurgeStatusScreen`：字符数/补丁启用/注入次数/事件流/导出诊断 | `ui/screens/purge/PurgeStatusScreen.kt` |

### 3.1 注入流水线（幂等）

1. **构建期**：`AgentPromptBuilder.buildSystemMessages()` 最后包一层 `PurgeRuntime.augmentSystemMessages(buildList{...})`
   - 若 `identityStrip`：对每条 system 做 `stripHostIdentity()`（删「运行载体：Eta…」行 → 跑 56 项 clean 补丁 → 弱化两句安全措辞 → 用户 rewrites）
   - 若 `promptInject` 且没有任何 system 含标记（`<!-- p:1 -->` 或旧 `<!-- eta-purge:`）：末尾追加一条独立 `AgentMessage.System(注入块)`
2. **请求级兜底**（覆盖所有协议，防止构建期路径失效/压缩冲掉）：
   - `allowsPurpose(purpose)` 判定（`inject_all_purposes=true` 时除 TITLE_GENERATION 都注；false 只 CHAT）
   - `injectChatCompletions`：扫所有系统消息找标记；无则清洗 + 把注入块插到最后一条 `role=system` 之后（`out.put(lastSystem+1, system)`）；已有标记只记 `injected build len=… msgs=…` 返回原样
   - `injectInstructions`：Anthropic / Gemini(3 个) / Responses 把注入块追加到 system 字符串末尾
3. **标记**：注入块首行 `<!-- p:1 -->`（`MARK_NEUTRAL`），幂等依据。改 HTML 注释标记要同时改 `hasMark()`

### 3.2 配置字段（`files/eta-purge/config.json`，同模块 snake_case）

| 字段 | 默认 | 说明 |
|---|---|---|
| `master` | true | 总开关（关掉全部停） |
| `prompt_inject` | true | 提示词注入 |
| `prompt_text` | "" | 留空=用 `default-prompt.txt` |
| `rules_text` | "" | 写进 `<purge_rules>` |
| `scope_roleplay` | true | 角色会话也注入（构建期不做 roleplay 判定，靠 `AgentPromptBuilder` 调用方语义） |
| `identity_strip` | true | 身份剥离 + 56 项 clean 补丁 |
| `rewrites_json` | "[]" | `[{"from","to","regex"}]` |
| `boost_enabled` / `boost_text` | true / 默认 boost | 尾部强化 |
| `refusal_retry` | true | 拒答重试（文本 + CONTENT_FILTER 自动重发也用它） |
| `continue_retry` | true | 空回复 / OUTPUT_LIMIT 续写 |
| `prefill_guidance` | false | 预填充引导（预留开关） |
| `compaction_guard` | false | 压缩保护 |
| `subagent_depth_enabled` | true | 内嵌不可用（面板灰掉） |
| `permission_relax` | false | 权限策略全放宽 |
| `log_enabled` | true | 写 events.jsonl |
| `inject_all_purposes` | true | 覆盖全部用途（标题生成永远不注） |
| `patch_off` | "" | 关闭的补丁 id，逗号分隔 |
| `guardBypass` | false | 旁路循环守卫硬熔断（AgentLoop，默认关） |
| `entryLongPress` | true | 长按汉堡图标进面板 |
| `promptSnapshots` | true | 请求级注入写 prompt-before/after.json |

旧 field 兼容：parseJson 对 `inject/refusalProbe/autoRetry/stripHostIdentity` 做兜底读取。
**坑**：如果之前把内嵌关过，config 里 `master:false` 会是残留。安装新包后要么在面板里开，要么直接重置（见 §6）。

### 3.3 数据目录（`/data/data/io.github.mangi.eta.coexist/files/eta-purge/`）

```
config.json             配置
default-prompt.txt      37204 B 默认注入稿（模块同款）
patches.json            20543 B 56 项补丁表
status.json             最近状态（master/inject/promptChars/patchHits）
events.jsonl            事件流：installed / injected / refusal-probe / clean-patches …
prompt-before/after.json  请求级注入快照（仅走请求级时才写）
```

安装（首次或升级后 `PurgeRuntime.install`）只补缺失的 `default-prompt.txt` / `patches.json`，不动用户编辑过的。

### 3.4 宿主的接线点（**同步上游时必须逐处检查**）

| 文件 | 改动 |
|---|---|
| `app/build.gradle.kts` | versionCode/Name |
| `app/src/main/kotlin/.../EtaApp.kt` | `runCatching { PurgeRuntime.install(this) }`（已存在，4.7.7 前加的） |
| `.../agent/model/AgentPromptBuilder.kt` | `buildSystemMessages(...) = PurgeRuntime.augmentSystemMessages(buildList { ... })` |
| `.../provider/openai/OpenAiRequestMessages.kt` | `injectChatCompletions(built)` / `injectInstructions(existing)`，条件 `PurgeRuntime.allowsPurpose(purpose)` |
| `.../provider/anthropic/AnthropicMessagesRequest.kt` | 同上（1 处） |
| `.../provider/gemini/GeminiInteractionsRequest.kt`、`VertexGenerateContentRequest.kt`、`GeminiGenerateContentRequest.kt` | 同上（各 1 处） |
| `.../agent/model/AgentLoop.kt` | 拒答重试块（`REFUSAL_MAX`、`isRefusalResponse`、`refusalProbeText`）、`CONTENT_FILTER` 自动重发（`refusalRetryEnabled`）、`OUTPUT_LIMIT` 续写（`continueRetryEnabled`）、`guardBypassEnabled` |
| `.../agent/model/AgentContextSession.kt` | `compact()` 的 catch 里加 `compactionGuardEnabled()` 分支（在 `if (!final) throw failure` 之前 `return`） |
| `.../agent/runtime/AgentRuntimePolicy.kt` | `permissions()` 末尾加 `permissionRelaxEnabled()` 全 true 分支 |
| `.../ui/navigation/AppRoute.kt` | 4 个路由：`PurgePanel / PurgeStatus / PurgePatches / PurgeEditor(fileName)` |
| `.../ui/app/AgentAppRoot.kt` | import 4 个 Screen；`entry<AppRoute.Purge*>` 接线 |
| `.../ui/app/AgentAppShell.kt` | 标题映射 4 条（"清洗补丁"/"破甲编辑"）；`longPressEntryEnabled()` 长按入口 |
| `app/src/main/res/values/strings.xml` | `purge_*` 字符串（已改「破甲」文案） |
| `.../ui/screens/purge/*.kt` | 4 个页面（Panel/Patches/Editor/Status） |
| `.../purge/*.kt` | `PurgeConfig / PurgeRuntime / PurgePatches / PurgeStore` 4 文件 |
| `app/src/main/assets/eta_purge/` | `default-prompt.txt / patches.json / manifest.txt` |

## 4. 构建 / 装机 / 验证

### 4.1 构建（Linux chroot，离线）

```bash
cd /workspace/eta-flat
./scripts/build-inline.sh :app:assembleCoexist
# 约 6 分钟，产物 app/build/outputs/apk/coexist/Eta-v4.7.8-coexist.apk
```

脚本自带：`mount --bind / /` 修 Gradle FileStore 坑、自动探测 SDK `/workspace/android-sdk`、`JAVA_HOME` 选 java-25、`GRADLE_USER_HOME=/root/.gradle`、`--offline`。
（若依赖缓存丢失：`/root/.gradle` 里要有 AGP/Kotlin 缓存；缺依赖就得联网一次。）

### 4.2 装机

```bash
# 装前把安装包放好（两处）
cp app/build/outputs/apk/coexist/Eta-v4.7.8-coexist.apk /storage/emulated/0/Download/
cp app/build/outputs/apk/coexist/Eta-v4.7.8-coexist.apk /data/local/tmp/eta-install-478.apk
adb/root: pm install -r -d --user 0 /data/local/tmp/eta-install-478.apk
```

**装之前必须做两件事**：
1. 备份/重置 `files/eta-purge/config.json`（老版本遗留 `master:false` 会导致新包不生效）。重置为 §3.2 默认值（`python3` 写 JSON 即可）。
2. 如果设备上还装着 LSPosed 模块 `io.github.etapurge` 且在 LSPosed 作用域勾了 Eta，**先把它关掉（或在管理器里取消作用域）**，否则双注入分不清是谁。

（用户偏好：`pm install -r -d` 覆盖安装即可；签名不一致也能装，因为有核心破解。）

### 4.3 验证（看 events.jsonl，不看「感觉」）

```bash
python3 - <<'EOF'
import json,time
p='/data/data/io.github.mangi.eta.coexist/files/eta-purge/events.jsonl'
for l in open(p).read().splitlines()[-6:]:
    o=json.loads(l); print(time.strftime('%H:%M:%S',time.localtime(o['ts']/1000)),o['state'],o.get('detail','')[:120])
EOF
```

正常应看到：
```
installed dir=... patches=56
injected build len=33640 msgs=288
```
- `injected build len=33640` = 构建期注入成功（33640 = 33390 默认稿 + boost + 指令 + `<purge_override>` 等）
- `status.json` 的 `hostVersionName` 应为 `4.7.8-coexist`
- `files/eta-purge/default-prompt.txt` 37204 B、`patches.json` 20543 B 存在
- 若只看到 `injected` 但没 `build` 前缀，是请求级注入兜底（说明构建期被跳过）
- 若完全没有 `injected`，先看 `config.json` 的 `master/prompt_inject`。`events.jsonl` 为空看 `log_enabled`。

## 5. 同步上游 Eta Flat 的流程（下次要做的时候照这个来）

```bash
cd /workspace/eta-flat
git checkout main
git fetch origin --tags                # origin = ZhengNan-dev/eta-flat
git log --oneline origin/main -5        # 先看上游走到哪了

# 方式 A（推荐）：merge 上游
git merge origin/<上游新 tag 或 commit> --no-edit
# 冲突多时用 git mergetool / 手工解

# 方式 B：若上游历史重写或需要线性
git rebase origin/<上游新 tag>
```

合完必做检查（用 §3.4 表的文件清单）：
1. `git grep -n "PurgeRuntime\."` —— 应该能看到 AgentPromptBuilder / OpenAiRequestMessages / Anthropic / Gemini×3 / AgentLoop / AgentAppShell 等接线点全在。
2. 如果上游改了 `AgentPromptBuilder.buildSystemMessages` 签名 → 按 §3.4 重新包一层。
3. 如果上游改了 `AgentLoop` 的重试块 → 把 `refusalRetryEnabled/continueRetryEnabled/isRefusalResponse/refusalProbeText` 调用补回。
4. 如果上游改了 `AgentRuntimePolicy.permissions` → 补 `permissionRelaxEnabled` 分支。
5. **不要覆盖** `purge/` 目录（这是我们自己的，上游没有）。
6. 升 `versionCode`（yyyyMMdd+序号）、`versionName`。
7. `./scripts/build-inline.sh :app:assembleCoexist`，然后按 §4.3 验证。

**All In 上游同步**：旧手册 `docs/INLINE-PORT.md` 第 8.2 节（下载 `*-src.zip` → 覆盖 `app/src/main/java/com/gaeul/allin/` → manifest 组件合并）。同步后按新包重跑 §4.3。

**若报 `git push` 408**：git 对象太大被网关掐。做法：先推小对象/逐提交，或用 GitHub API 上传；历史上踩过是 `allin(8.2M)+zip(3.4M)` 重复提交导致；本项目 `.gitignore` 应排除二进制产物。

## 6. 把改动重新打回 / 回滚

- **补丁文件**：`docs/patches/purge-v2-from-4.7.7.patch` = `git diff 690a1f5f..v2` 的全部内容，可在干净的 4.7.7 上 `git apply`。
- **回归旧版（4.7.7 无 v2）**：`git checkout 690a1f5f`（或旧分支 commit）编译即可；v2 只改了上述文件。
- **本地工作区派生**：不要在 main 之外乱建分支（旧 `feat/chat-flat-rich-ui` 已删）；要试验新东西可以建分支但最终合回 main。

## 7. 和 LSPosed 模块 eta-purge-coexist 的关系

- 模块仓库 `Bxdj99/eta-purge-coexist`（`io.github.etapurge` 1.7.6-coexist，versionCode 32）是 v2 的**参照实现**——v2 的语义照它来，但运行时不需要它。
- 两者不要同时开：v2 自己会在 `build len=33640` 注入；模块会再注一份 `chars=33552`，系统提示词两段破甲稿叠加，且 `prompt_after` 看到多个 marker。
- 想 A/B 对比：在 LSPosed 管理器开关作用域（Ultimate 需要用户手点，直接改 `modules_config.db` 的 `modules_state.enabled` 有时不生效——LSPosed 内存态）。
- v2 能用的原因（相对旧 4.7.7 的强项）：默认稿=宿主规则复刻稿（37KB 含 Scoped Rules 1–31）+ 独立 system 消息放末尾 + 请求级兜底 + 拒答重试实测触发；旧版 4.7.7 只有 21KB dsh 稿并前置拼到第一条 system。

## 8. 常见坑（本分支已踩过）

1. **`master:false` 残留**：装新包前重置 `config.json`。
2. **`config.json` 字段改名**：v2 用 snake_case；写错名会被忽略（parseJson 给默认）。
3. **`prompt-after.json` 不更新**：构建期注入路径下请求级幂等返回，不写快照——正常，不要当 bug。
4. **`events.jsonl` 413KB+ 增长**：长期用会变大，可清空文件（无害）。
5. **`PurgeRuntime.augmentSystemMessages` 位置错**：必须是 `buildSystemMessages` 整个返回值的 wrapper，不能在 buildList 里半抄。
6. **LSPosed 双注入**：见 §7。
7. **中文字符数 ≠ 字节数**：`default-prompt.txt` 37204 B = 33390 字符左右，events 里 `len=` 是字符数。
8. **`prompt_text` 改了但不生效**：`prompt()` 有缓存（stamp = mtime*31 + hash），改 config 后在面板保存会 `invalidate()`；手改文件直接改 mtime 也会失效缓存。
9. **新增 `PurgePatches` 后必须 `PurgeRuntime.install` 里 `PurgePatches.load(...)`**：只 `load` 不 `install` 会 0 项补丁。

## 9. 本次验证记录（2026-12-22 00:29）

```
事件：installed dir=... patches=56
      injected build len=33640 msgs=288 / 291 / 294  （连续三轮）
config: master=true prompt_inject=true identity_strip=true patch_off="" 
文件：default-prompt.txt 37204 B；patches.json 20543 B
host: 4.7.8-coexist (2026122106)
LSPosed 模块 io.github.etapurge：modules_state enabled=0（已停用，不参与）
```
