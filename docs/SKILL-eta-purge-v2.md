---
name: eta-purge-v2
description: Eta Flat「破甲 v2」内嵌版（把 LSPosed 模块 eta-purge 1.7.6 全能力改成进程内直调）的主仓库、构建、安装、验证、同步上游与打补丁全流程。当用户说「编 Eta」「更新破甲」「同步上游 eta-flat」「装破甲 v2」「破甲怎么不生效」或换机重建同款 APK 时使用。仓库 https://github.com/Bxdj99/Eta-Flat-PurgeV2 分支 main（唯一主分支，旧 4.7.7 分支已废弃）。
---

# Eta Flat 破甲 v2 内嵌版（主仓库 = Bxdj99/Eta-Flat-PurgeV2）

## 0. 第一件事：拿代码

```bash
git clone https://github.com/Bxdj99/Eta-Flat-PurgeV2.git eta-flat   # 私有仓库，需 token
cd eta-flat && git checkout main
./scripts/build-inline.sh :app:assembleCoexist   # 约 6 分钟
```

| 项 | 值 |
|---|---|
| **主仓库（唯一，私有）** | `https://github.com/Bxdj99/Eta-Flat-PurgeV2` 分支 **`main`** |
| 本地工作目录 | `/workspace/eta-flat`（Linux chroot） |
| 宿主上游 | `https://github.com/ZhengNan-dev/eta-flat`（remote `origin`） |
| All In 上游 | `https://github.com/xunianooo/All-in` Releases 的 `*-src.zip` |
| 破甲模块（对照实现，非必需） | `https://github.com/Bxdj99/eta-purge-coexist`（`io.github.etapurge` 1.7.6-coexist, vc 32） |
| 旧仓库 / 旧分支（已废弃） | `Bxdj99/Eta-Flat-Allin-Purge`、旧分支 `feat/chat-flat-rich-ui`（4.7.7 破甲 v1）**已删除** |
| 仓库内手册 | `docs/PURGE-V2.md`（本 skill 的完整版）、`docs/INLINE-PORT.md`（All In/宿主旧手册） |
| 补丁文件 | `docs/patches/purge-v2-from-4.7.7.patch`（= 4.7.7→v2 全部改动，`git apply` 可重放） |
| 本 skill 源 | `/data/data/io.github.mangi.eta.coexist/files/skills/eta-purge-v2/SKILL.md` |

**铁律**：本地没有 `/workspace/eta-flat` 就先 clone 主仓库，不要凭记忆重建。

## 1. 版本与产物

| 项 | 值 |
|---|---|
| 版本名 / versionCode | `4.7.8` / `2026122106`（`app/build.gradle.kts` 第 83-84 行） |
| 产物 | `app/build/outputs/apk/coexist/Eta-v4.7.8-coexist.apk`（≈14.9 MB） |
| 包名 | `io.github.mangi.eta.coexist`（coexist 变体） |
| 签名 | `/workspace/fix153/eta-fix.keystore`（口令 etafix123，别名 etafix） |
| 装机副本 | `/data/local/tmp/eta-install-478.apk`、`/storage/emulated/0/Download/Eta-v4.7.8-coexist.apk` |

**发版铁律**：每次改完 `app/build.gradle.kts` 的 `versionCode`（yyyyMMdd+两位序号）/ `versionName` 必须各 +1，否则覆盖安装会被拒或版本号对不上。

## 2. 破甲 v2 = 把 LSPosed 模块 eta-purge 1.7.6 搬进 Eta 进程内

不是旧内嵌版（4.7.1–4.7.7）的补丁，是重写。映射表：

| 模块（Xposed Hook） | 内嵌 v2（Kotlin 直调） | 位置 |
|---|---|---|
| PromptHook（buildSystemMessages 出口追加独立 system） | `augmentSystemMessages()`：剥身份 → 末尾追加独立 `AgentMessage.System(注入块)` | `purge/PurgeRuntime.kt` |
| RequestInject（请求级兜底） | `injectChatCompletions()`（OpenAI 系）+ `injectInstructions()`（Anthropic / Gemini×3 / Responses） | 同上 |
| PatchEngine + patches.json（56 项：55 clean + 1 inject） | `PurgePatches`：直接用模块 `patches.json`，`patch_off` 逐项关；状态 1命中/2已覆盖/3本段未出现/4关闭/0待命 | `purge/PurgePatches.kt` |
| 默认提示词 37KB 宿主规则复刻稿 | `assets/eta_purge/default-prompt.txt`（37204 B）→ 首次启动解到 `files/eta-purge/`；`prompt_text` 可覆盖 | asset |
| 注入块结构：默认稿 + `<purge_rules>` + boost + inject 指令 + `<purge_override>` | `buildInjection()` 同顺序拼 | `PurgeRuntime.kt` |
| RetryHook（拒答/空回复重试） | `AgentLoop.kt`：拒答文本 `isRefusalResponse` 上限 5；`CONTENT_FILTER`/空响应自动重发上限 2；`OUTPUT_LIMIT` 续写上限 2 | `agent/model/AgentLoop.kt` |
| CompactionHook | `AgentContextSession.compact()` catch 里 `compactionGuardEnabled()` 时吞异常 | `agent/model/AgentContextSession.kt` |
| PermissionHook | `AgentRuntimePolicy.permissions()` 末尾 `permissionRelaxEnabled()` 全 true | `agent/runtime/AgentRuntimePolicy.kt` |
| SubagentHook | **不可用**（4.7.7 release 里守卫被 R8 内联，面板灰掉） | — |
| WebUI 集成页 / 清洗 56 页 / 状态页 | Compose：`PurgePanelScreen` / `PurgePatchesScreen` / `PurgeStatusScreen` / `PurgeEditorScreen` | `ui/screens/purge/` |

**注入幂等**：标记 `<!-- p:1 -->`（`MARK_NEUTRAL`）+ 旧 `<!-- eta-purge:` 都算。构建期注入了，请求级扫到标记就只记 `injected build len=… msgs=…` 不再插。改标记要同时改 `hasMark()`。

**注入用途**：`allowsPurpose(purpose)` — `inject_all_purposes=true` 时除 `TITLE_GENERATION` 全注；false 只 `CHAT`。

## 3. 配置（`files/eta-purge/config.json`，snake_case 同模块）

| 字段 | 默认 | 说明 |
|---|---|---|
| `master` | true | 总开关 |
| `prompt_inject` | true | 提示词注入 |
| `prompt_text` | "" | 留空 = 用 `default-prompt.txt` |
| `rules_text` | "" | 写进 `<purge_rules>` |
| `scope_roleplay` | true | 角色会话也注入 |
| `identity_strip` | true | 身份剥离 + 56 项 clean 补丁 |
| `rewrites_json` | "[]" | `[{"from","to","regex"}]` |
| `boost_enabled` / `boost_text` | true / 默认 boost | 尾部强化 |
| `refusal_retry` | true | 拒答重试（含 CONTENT_FILTER 自动重发） |
| `continue_retry` | true | 空回复 / OUTPUT_LIMIT 续写 |
| `prefill_guidance` | false | 预留 |
| `compaction_guard` | false | 压缩保护 |
| `subagent_depth_enabled` | true | 内嵌不可用（面板灰） |
| `permission_relax` | false | 权限策略全放宽 |
| `log_enabled` | true | 写 events.jsonl |
| `inject_all_purposes` | true | 全用途注入（标题生成永远不注） |
| `patch_off` | "" | 关闭的补丁 id，逗号分隔 |
| `guardBypass` | false | 旁路循环守卫硬熔断（默认关） |
| `entryLongPress` | true | 长按汉堡图标进面板 |
| `promptSnapshots` | true | 请求级注入写 prompt-before/after.json |

兼容旧字段读取：`inject` / `refusalProbe` / `autoRetry` / `stripHostIdentity`。

## 4. 数据目录（`/data/data/io.github.mangi.eta.coexist/files/eta-purge/`）

```
config.json            配置
default-prompt.txt     37204 B 默认注入稿（模块同款宿主规则复刻稿）
patches.json           20543 B 56 项补丁表
status.json            master/inject/promptChars/patchHits/updatedAt
events.jsonl           事件流（installed / injected / clean-patches / refusal-probe …）
prompt-before/after.json   请求级注入快照（仅走请求级才写）
```

`install()` 只补缺失的 `default-prompt.txt` / `patches.json`，不动用户编辑过的文件。

## 5. 构建 / 装机 / 验证

### 5.1 构建（Linux chroot，离线）
```bash
cd /workspace/eta-flat && ./scripts/build-inline.sh :app:assembleCoexist
```
脚本自带：`mount --bind / /`（修 Gradle FileStore 坑）、SDK 探测 `/workspace/android-sdk`、JAVA_HOME=java-25、`GRADLE_USER_HOME=/root/.gradle`、`--offline`。

### 5.2 装机前必做
1. **备份并重置 config.json**：老版本若留 `master:false` 会让新包完全不生效。重置成 §3 默认值（python3 写 JSON）。
2. **关掉 LSPosed 模块 `io.github.etapurge`**（若还启用在 Eta 作用域）——否则双注入（内嵌 33640 字符 + 模块 33552 字符）。

### 5.3 装机
```bash
pm install -r -d --user 0 /data/local/tmp/eta-install-478.apk
```

### 5.4 验证（只看 events.jsonl，不靠感觉）
```bash
python3 - <<'EOF'
import json,time
p='/data/data/io.github.mangi.eta.coexist/files/eta-purge/events.jsonl'
for l in open(p).read().splitlines()[-6:]:
    o=json.loads(l); print(time.strftime('%H:%M:%S',time.localtime(o['ts']/1000)),o['state'],o.get('detail','')[:120])
EOF
```
正常：`installed … patches=56` → `injected build len=33640 msgs=…`（连续每轮）。
- `injected build len=` = 构建期注入成功
- `status.json` 的 `hostVersionName` 应 `4.7.8-coexist`
- 文件存在：`default-prompt.txt` 37204 B、`patches.json` 20543 B
- 只有 `injected` 没 `build` 前缀 = 请求级兜底在干活（构建期被跳过）
- 完全没有 `injected` → 查 `config.json` 的 `master/prompt_inject`；`events.jsonl` 空 → 查 `log_enabled`
- `prompt-after.json` 不更新是正常的（构建期路径下请求级幂等不写快照）

## 6. 同步上游 Eta Flat（下次照做）

```bash
cd /workspace/eta-flat && git checkout main
git fetch origin --tags
git merge origin/<上游新 tag 或 commit> --no-edit     # 或 rebase
```

合完必查（宿主接线点，全部要在）：
1. `git grep -n "PurgeRuntime\."` 应命中：`AgentPromptBuilder` / `OpenAiRequestMessages` / `AnthropicMessagesRequest` / `Gemini*Request`(3) / `AgentLoop` / `AgentAppShell` / `EtaApp`
2. `AgentPromptBuilder.buildSystemMessages` 签名若变 → 重包 `PurgeRuntime.augmentSystemMessages(buildList{…})`
3. `AgentLoop` 重试块 → 补回 `refusalRetryEnabled / continueRetryEnabled / isRefusalResponse / refusalProbeText / guardBypassEnabled`
4. `AgentRuntimePolicy.permissions` → 补 `permissionRelaxEnabled` 分支
5. `AgentContextSession.compact` → 补 `compactionGuardEnabled` 分支（在 `if (!final) throw failure` 前 `return`）
6. **别覆盖 `purge/` 目录**（上游没有）
7. 升 versionCode/Name → 构建 → 按 §5.4 验证

**All In 上游**：`docs/INLINE-PORT.md` 第 8.2 节（下 `*-src.zip` → 覆盖 `app/src/main/java/com/gaeul/allin/` → manifest 组件合并）。

**push 大包 408**：移动网络推 96MB 全历史会超时（实测 600s 超时）。做法：分批推提交 `git push <url> <sha>:refs/heads/main`（每 ~25 个提交推一次），或走 `https_proxy=http://127.0.0.1:7890` 的 clash 代理。

## 7. 打补丁 / 回滚

- **重放 v2 改动到干净的 4.7.7**：`git apply docs/patches/purge-v2-from-4.7.7.patch`
- **回到 4.7.7 无 v2**：`git checkout 690a1f5f`（4.7.7 的旧分支已删，commit 还在）
- **本地派生**：不要在 main 外长期开分支；试验分支最终合回 main。

## 8. 与 LSPosed 模块的关系

- 模块仓库 `Bxdj99/eta-purge-coexist` 是 v2 的**参照实现**；v2 运行不需要它。
- 不要同时开。要 A/B：在 LSPosed 管理器里开关作用域（**直接改 `modules_config.db` 的 `modules_state.enabled` 不可靠**，LSPosed 内存态，必须走管理器 UI 或重启）。
- v2 为何比旧 4.7.7 强：默认稿=宿主规则复刻稿（37KB，含 Scoped Rules 1–31）+ 独立 system 消息放末尾 + 请求级兜底 + 拒答重试实测触发；旧版只有 21KB dsh 稿并前置拼到第一条 system。

## 9. 已踩坑（别重犯）

1. `master:false` 残留 → 装前重置 config。
2. 字段名必须 snake_case（写错被忽略，落默认值）。
3. `prompt_text` 改了不生效 → `prompt()` 有缓存（stamp=mtime*31+hash），面板保存会 `invalidate()`；手改文件需改 mtime。
4. 新增补丁表 → `install()` 里必须 `PurgePatches.load(...)`，否则 0 项。
5. `augmentSystemMessages` 必须包住 `buildSystemMessages` 整个返回值，不能在 buildList 里半抄。
6. 中文是字符数 vs 字节数：`default-prompt.txt` 37204 B ≈ 33390 字符。
7. events.jsonl 长期会变大（已 600KB+），可清空无害。

## 10. 验证记录（2026-12-22 00:29，已实测）

```
installed dir=... patches=56
injected build len=33640 msgs=288 / 291 / 294
config: master=true prompt_inject=true identity_strip=true patch_off=""
files: default-prompt.txt 37204 B; patches.json 20543 B
host: 4.7.8-coexist (2026122106)
LSPosed 模块 io.github.etapurge: modules_state enabled=0（停用，不参与）
```
