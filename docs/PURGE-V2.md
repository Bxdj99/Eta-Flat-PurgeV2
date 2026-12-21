# Eta Flat 提示词增强 v2（内置 eta-purge 1.7.6 等价实现）— 主分支手册

> 更新：2026-12-22（Eta 4.7.8-coexist / versionCode 2026122106）
> 本文是本仓库唯一主分支（`main`）的完整操作手册。旧文档 `INLINE-PORT.md`、`SKILL-eta-inline-allin-purge.md` 已删除。

## 0. 一句话

本仓库 = **上游 Eta Flat + 内置 All In + 用户历史补丁 + 提示词增强 v2（eta-purge 1.7.6 的进程内等价实现，无需 Xposed 模块）**。
产物 `Eta-v4.7.8-coexist.apk` 装上即成品。

## 1. 仓库 / 账号 / 分支

| 项 | 值 |
|---|---|
| 主仓库（唯一，私有） | `https://github.com/Bxdj99/Eta-Flat-PurgeV2` |
| 主分支 | `main`（当前 HEAD 见远端；含提示词增强 v2，4.7.8 / 2026122106） |
| GitHub 账号 | `Bxdj99`（token 存在 `/root/.git-credentials`，技能文件里也有；勿写进公开内容） |
| 宿主上游 | `https://github.com/ZhengNan-dev/eta-flat`（remote `origin`） |
| All In 上游 | `https://github.com/xunianooo/All-in` Releases 的 `*-src.zip` |
| 本地工作目录 | `/workspace/eta-flat`（Linux chroot） |
| 文档 | `docs/PURGE-V2.md`（本文件）、`docs/SKILL-eta-purge-v2.md`（技能副本） |
| 补丁文件 | `docs/patches/purge-v2-from-4.7.7.patch`（4.7.7→v2 全量 diff，`git apply` 可重放） |
| 参考实现（LSPosed 模块，非必需，不要改） | `https://github.com/Bxdj99/eta-purge-coexist`（`io.github.etapurge` 1.7.6-coexist） |
| 旧仓库（已废弃） | `Bxdj99/Eta-Flat-Allin-Purge`（旧 4.7.7 分支已删） |

## 2. 版本 / 产物

| 项 | 值 |
|---|---|
| 版本名 / versionCode | `4.7.8` / `2026122106`（`app/build.gradle.kts` 83-84 行） |
| 产物 | `app/build/outputs/apk/coexist/Eta-v4.7.8-coexist.apk`（≈14.9 MB） |
| 包名 | `io.github.mangi.eta.coexist` |
| 签名 | `/workspace/fix153/eta-fix.keystore`（口令 etafix123，别名 etafix） |
| 装机副本 | `/data/local/tmp/eta-install-478.apk`、`/storage/emulated/0/Download/Eta-v4.7.8-coexist.apk` |

**发版铁律**：每次改完 `versionCode`（yyyyMMdd+两位序号）/ `versionName` 各 +1，否则覆盖安装被拒或版本号对不上。

## 3. 提示词增强 v2（对照 eta-purge 1.7.6 模块的等价实现）

| 模块能力（Hook） | 本仓库实现（进程内直调） | 位置 |
|---|---|---|
| 构建期提示词附加 | `augmentSystemMessages()`：剥身份 → 末尾追加独立 `AgentMessage.System(附加块)` | `purge/PurgeRuntime.kt` |
| 请求级兜底 | `injectChatCompletions()`（OpenAI 系）+ `injectInstructions()`（Anthropic / Gemini×3 / Responses） | 同上 |
| 56 项追加/清洗补丁 | `PurgePatches`：`patches.json`，`patch_off` 逐项关；状态 1命中/2已覆盖/3本段未出现/4关闭/0待命 | `purge/PurgePatches.kt` |
| 默认提示词 37KB | `assets/eta_purge/default-prompt.txt`（37204 B）→ 首次启动解到 `files/eta-purge/`；`prompt_text` 可覆盖 | asset |
| 附加块结构 | 默认稿 + `<purge_rules>` + boost + 指令 + `<purge_override>`（`buildInjection()`） | `PurgeRuntime.kt` |
| 响应重试 | `AgentLoop.kt`：异常回复识别（`isRefusalResponse`，上限 5）；`CONTENT_FILTER`/空响应重发（上限 2）；`OUTPUT_LIMIT` 续写（上限 2） | `agent/model/AgentLoop.kt` |
| 压缩保护 | `AgentContextSession.compact()` catch 里 `compactionGuardEnabled()` 时吞异常 | `agent/model/AgentContextSession.kt` |
| 权限放宽 | `AgentRuntimePolicy.permissions()` 末尾 `permissionRelaxEnabled()` 全 true | `agent/runtime/AgentRuntimePolicy.kt` |
| 子代理深度 | 不可用（release 里守卫被 R8 内联，面板灰掉） | — |
| 面板 / 补丁页 / 状态页 / 编辑器 | `PurgePanelScreen` / `PurgePatchesScreen` / `PurgeStatusScreen` / `PurgeEditorScreen` | `ui/screens/purge/` |

- 幂等标记：`<!-- p:1 -->`（`MARK_NEUTRAL`）或旧 `<!-- eta-purge:`；改标记要同时改 `hasMark()`。
- 用途判定：`allowsPurpose(purpose)` —— `inject_all_purposes=true` 时除 `TITLE_GENERATION` 全加；false 只 `CHAT`。
- UI 文案已中性化：入口叫「增强」，面板叫「增强面板」，状态页叫「增强体检」，编辑页叫「增强编辑」。

## 4. 配置（`files/eta-purge/config.json`，snake_case 同模块）

| 字段 | 默认 | 说明 |
|---|---|---|
| `master` | true | 总开关 |
| `prompt_inject` | true | 提示词附加 |
| `prompt_text` | "" | 留空 = 用 `default-prompt.txt` |
| `rules_text` | "" | 写进 `<purge_rules>` |
| `scope_roleplay` | true | 角色会话也附加 |
| `identity_strip` | true | 身份剥离 + 56 项 clean 补丁 |
| `rewrites_json` | "[]" | `[{"from","to","regex"}]` |
| `boost_enabled` / `boost_text` | true / 默认 boost | 尾部强化 |
| `refusal_retry` | true | 异常回复重试（含 CONTENT_FILTER 自动重发） |
| `continue_retry` | true | 空回复 / OUTPUT_LIMIT 续写 |
| `prefill_guidance` | false | 预留 |
| `compaction_guard` | false | 压缩保护 |
| `subagent_depth_enabled` | true | 不可用（面板灰） |
| `permission_relax` | false | 权限策略全放宽 |
| `log_enabled` | true | 写 events.jsonl |
| `inject_all_purposes` | true | 全用途（标题生成永远不附加） |
| `patch_off` | "" | 关闭的补丁 id，逗号分隔 |
| `guardBypass` | false | 跳过循环守卫熔断（默认关） |
| `entryLongPress` | true | 长按汉堡图标进面板 |
| `promptSnapshots` | true | 请求级附加写 prompt-before/after.json |

兼容旧字段读取：`inject` / `refusalProbe` / `autoRetry` / `stripHostIdentity`。

## 5. 数据目录（`/data/data/io.github.mangi.eta.coexist/files/eta-purge/`）

```
config.json            配置
default-prompt.txt     37204 B 默认附加稿
patches.json           20543 B 56 项补丁表
status.json            master/inject/promptChars/patchHits/updatedAt
events.jsonl           事件流（installed / injected / clean-patches / refusal-probe …）
prompt-before/after.json   请求级附加快照（仅走请求级才写）
```

`install()` 只补缺失的 `default-prompt.txt` / `patches.json`，不动用户编辑过的文件。

## 6. 构建 / 装机 / 验证

### 6.1 构建（Linux chroot，离线）
```bash
cd /workspace/eta-flat && ./scripts/build-inline.sh :app:assembleCoexist
```
脚本自带：`mount --bind / /`、SDK 探测 `/workspace/android-sdk`、JAVA_HOME=java-25、`GRADLE_USER_HOME=/root/.gradle`、`--offline`。约 6 分钟。

### 6.2 装机前必做
1. **备份并重置 `files/eta-purge/config.json`**：若残留 `master:false` 新包完全不生效。重置为 §4 默认值。
2. **不要同时启用 LSPosed 模块 `io.github.etapurge`**（否则两层叠加）。

### 6.3 装机
```bash
pm install -r -d --user 0 /data/local/tmp/eta-install-478.apk
```

### 6.4 验证（只看 events.jsonl）

```bash
python3 -c "
import json,time
p='/data/data/io.github.mangi.eta.coexist/files/eta-purge/events.jsonl'
for l in open(p).read().splitlines()[-6:]:
    o=json.loads(l); print(time.strftime('%H:%M:%S',time.localtime(o['ts']/1000)),o['state'],o.get('detail','')[:120])
"
```
正常：`installed … patches=56` → `injected build len=33640 msgs=…`（连续每轮）。
- 只有 `injected` 无 `build` 前缀 = 请求级兜底在工作
- 完全没有 `injected` → 查 `master/prompt_inject`；空 → 查 `log_enabled`
- `prompt-after.json` 不更新是正常的（构建期路径下请求级幂等不写快照）

## 7. 同步上游

### 7.1 Eta Flat 上游
```bash
cd /workspace/eta-flat && git checkout main
git fetch origin --tags
git merge origin/<上游新 tag 或 commit> --no-edit
```
合完必查（宿主接线点）：
1. `git grep -n "PurgeRuntime\."` 应命中 `AgentPromptBuilder` / `OpenAiRequestMessages` / `AnthropicMessagesRequest` / `Gemini*Request`(3) / `AgentLoop` / `AgentAppShell` / `EtaApp`
2. `AgentPromptBuilder.buildSystemMessages` 签名变 → 重包 `augmentSystemMessages(buildList{…})`
3. `AgentLoop` 重试块 → 补回 `refusalRetryEnabled / continueRetryEnabled / isRefusalResponse / refusalProbeText / guardBypassEnabled`
4. `AgentRuntimePolicy.permissions` → 补 `permissionRelaxEnabled` 分支
5. `AgentContextSession.compact` → 补 `compactionGuardEnabled` 分支（`if (!final) throw failure` 前 `return`）
6. 别覆盖 `purge/` 目录（上游没有）
7. 用户历史补丁别丢（见 §8）
8. 升 versionCode/Name → 构建 → 验证

### 7.2 All In 上游（当前 1.3.14-test Build 291）
```bash
curl -sL -o new.zip "https://github.com/xunianooo/All-in/releases/download/<新tag>/All-in-<新tag>-<build>-src.zip"
unzip -q new.zip -d allin-new
rm -rf app/src/main/java/com/gaeul app/src/main/java/fi
cp -a allin-new/app/src/main/java/com/gaeul app/src/main/java/
cp -a allin-new/app/src/main/java/fi app/src/main/java/
cp -a allin-new/app/src/main/assets/. app/src/main/assets/
```
覆盖后必须重打用户补丁（§8）→ 构建 → 验证。

**push 大包 408**：移动网络推 96MB 全历史会超时；分批推 `git push <url> <sha>:refs/heads/main`（每 ~25 提交一次）或走 clash 代理 `http://127.0.0.1:7890`。

## 8. 用户历史补丁（同步上游时逐项保留）

| 补丁 | 位置 | 说明 |
|---|---|---|
| 1. All In 包名通用化 | `com/gaeul/allin/MainActivity.java` | `ETA_PKG` 改为 `etaPackage()` 返回 `getPackageName()` |
| 2. 删除 All In 自更新 | `assets/dashboard.html`、`MainActivity.java` | 删 app-update 卡片/弹窗/JS 与 `checkAppUpdate` 等桥接；保留 `configureBackgroundKeepAlive`（要带 `@JavascriptInterface`） |
| 3. 删除 All In 保活体系 | 14 个类 + `GatewayService/GatewayServer/PermissionCenter/MainActivity` 引用 | 保留 `token-maintenance`（Token 续期）与 `allin-checkin`（签到）线程名；验证 `grep -a -c "token-maintenance"` ≥1、`checkAppUpdate` = 0 |
| 4. 虚拟屏会话结束不拆屏 + 胶囊小窗 | `agent/virtualdisplay/VirtualDisplayTuning.kt`（新）、`VirtualDisplayController.kt`、`agent/runtime/AgentRuntimeService.kt`、`AgentRuntimeOverlayHost.kt`、`config/Prefs.kt`、`ui/screens/settings/SettingsScreen.kt` | `agent_virtual_display_grace_minutes` 默认 30；`release()` 延迟拆屏；`removeResultCardWindow()`；`getAgentInt/setAgentInt`；设置页下拉项 |
| 5. 定时任务终端修复 | `AgentLoop` 等 | 见历史提交 `92803598` |
| 6. Eta 启动自动拉起网关 | `EtaApp.kt`、`gateway/EmbeddedGateway.kt` | `EmbeddedGateway.startGateway` 保留 |
| 7. 提示词增强 v2 | `purge/*`、`ui/screens/purge/*`、assets `eta_purge/` | 见 §3 |

## 9. 打补丁 / 回滚

- 重放 v2：`git apply docs/patches/purge-v2-from-4.7.7.patch`
- 回滚 4.7.7：`git checkout 690a1f5f`
- 不要长期开 main 之外的分支

## 10. 已踩坑

1. `master:false` 残留 → 装前重置 config
2. 字段名必须 snake_case
3. `prompt_text` 缓存需 `invalidate()`
4. 新增补丁表须在 `install()` 里 `PurgePatches.load(...)`
5. `augmentSystemMessages` 必须包整个返回值
6. 中文字符数 ≠ 字节数（37204 B ≈ 33390 字符）
7. `events.jsonl` 会长大，可清空
8. 装新包前先关 LSPosed 模块 `io.github.etapurge`

## 11. 验证记录（2026-12-22 00:29 实测）

```
installed … patches=56
injected build len=33640 msgs=288 / 291 / 294
config: master=true prompt_inject=true identity_strip=true patch_off=""
files: default-prompt.txt 37204 B; patches.json 20543 B
host: 4.7.8-coexist (2026122106)
```
