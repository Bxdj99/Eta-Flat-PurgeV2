# Eta Flat + ETA-purge + All In 内嵌移植手册

本文档记录「Eta Flat」仓库如何内嵌两个上游项目，以及换机后如何从零复现。

---

## 一、三者关系（谁内嵌到谁）

```
Eta Flat (io.github.mangi.eta / .coexist)   ← 宿主，最终产物
├── 内置 ETA-purge（源码级重写，无 Xposed）
│     来源：第三方 Eta 内置包 Eta-4.0.0-allin-purge.apk 里的 assets/eta_purge/
│     方式：assets 资源 + Kotlin 接线层 PurgeRuntime
└── 内置 All In（com.gaeul.allin，完整 Java 源码并入同包）
      来源：https://github.com/xunianooo/All-in Releases 的 *-src.zip
      方式：Java 源码 + manifest 组件合并，与宿主同进程
```

关键点：**两个都是「源码级/资源级」内嵌，不是装两个 App，也不是 Xposed Hook。**

---

## 二、版本对应表

| 项 | 值 | 位置 |
|---|---|---|
| 宿主 Eta Flat | 4.7.0 (2026122001) | `app/build.gradle.kts` L83-84 |
| 内嵌 All In | 1.3.14-test (Build 291) | `app/src/main/java/com/gaeul/allin/` |
| ETA-purge 骨架 | 3.7.2-embed | `app/src/main/assets/eta_purge/` |
| 构建产物 | `Eta-v4.7.0-coexist.apk` | `app/build/outputs/apk/coexist/` |
| 推送仓库 | `https://github.com/Bxdj99/Eta-por` 分支 `por-allin-purge` | git remote `bxdj` |

---

## 三、从上游拉取

### 3.1 宿主 Eta Flat

```bash
git clone --depth 1 https://github.com/ZhengNan-dev/eta-flat.git
cd eta-flat
git fetch --unshallow origin   # 必须补全历史，否则推送缺对象
```

### 3.2 All In 最新版

```bash
# 查最新 release
curl -sL "https://api.github.com/repos/xunianooo/All-in/releases/latest" \
  | grep -o '"browser_download_url": *"[^"]*"'

# 下载源码包（认 *-src.zip，不要 APK）
curl -sL -o src.zip "https://github.com/xunianooo/All-in/releases/download/<tag>/All-in-<tag>-<build>-src.zip"
unzip -q src.zip -d allin-src
```

**重要：必须用 `-src.zip` 源码包，不能用 release APK 反编译**——APK 里代码被 R8 混淆，无法维护。

---

## 四、内嵌 All In 的步骤

### 4.1 复制源码

```bash
# Java 源码（263 个文件：259 个 com/gaeul/allin + 4 个 fi/iki/elonen）
mkdir -p app/src/main/java/com/gaeul
cp -a allin-src/app/src/main/java/com/gaeul/. app/src/main/java/com/gaeul/
cp -a allin-src/app/src/main/java/fi app/src/main/java/

# assets（43 个：dashboard.html / default_config.json / provider-icons / licenses）
cp -a allin-src/app/src/main/assets/. app/src/main/assets/

# 资源（2 个）
cp allin-src/app/src/main/res/xml/keepalive_accessibility.xml app/src/main/res/xml/  # 若已删保活可跳过
cp allin-src/app/src/main/res/drawable/ic_tile_gateway.xml app/src/main/res/drawable/
```

### 4.2 manifest 合并

在 `app/src/main/AndroidManifest.xml` 的 `</application>` 前插入 All In 组件。

**内嵌版必须做的三处改动**（与独立 All In 的区别）：

| 改动 | 独立 All In | 内嵌版 | 原因 |
|---|---|---|---|
| MainActivity | `exported=true` + MAIN/LAUNCHER | `exported=false`，无 intent-filter | 桌面不出现第二个图标 |
| AppUpdateJobService | `enabled` 默认 | `enabled=false` | 禁止独立自更新覆盖宿主 |
| 保活组件 | 全部启用 | **整块删除** | 网关与 Eta 同进程，不需要独立保活 |

内嵌后 manifest 只保留：

```xml
<activity android:name="com.gaeul.allin.MainActivity" android:exported="false" />
<activity android:name="com.gaeul.allin.LoginActivity" android:exported="false" />
<service android:name="com.gaeul.allin.GatewayService"
    android:exported="false" android:stopWithTask="false"
    android:foregroundServiceType="dataSync|specialUse|mediaPlayback">
    <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE" android:value="..." />
</service>
```

### 4.3 gradle 依赖

`app/build.gradle.kts` 的 dependencies 加：

```kotlin
implementation("org.nanohttpd:nanohttpd:2.3.1")
implementation("com.github.luben:zstd-jni:1.5.7-28@aar")
```

okhttp 用宿主已有的（版本不同但 API 兼容）。

### 4.4 补 R 引用

All In 代码在独立包时用自己的 R，并入宿主后要改用宿主 R。涉及文件：

```java
// 删保活后只剩 GatewayService.java 需要补 R（GatewayTileService 已在补丁3删除）
// app/src/main/java/com/gaeul/allin/GatewayService.java
package com.gaeul.allin;

import io.github.mangi.eta.R;   // ← 补这行
```

### 4.5 包名通用化

All In 内部写死了 `io.github.mangi.eta`（返回 Eta 按钮）。coexist 变体包名是
`io.github.mangi.eta.coexist`，必须改成取自身包名：

```java
// MainActivity.java
private final String etaPackage() { return getPackageName(); }
// 所有 getLaunchIntentForPackage(ETA_PKG) → getLaunchIntentForPackage(etaPackage())
```

### 4.6 入口

`app/src/main/kotlin/io/github/mangi/eta/gateway/EmbeddedGateway.kt`：

- `openPanel(context)` — 设置页「All In」入口，显式 ComponentName 拉起面板
- `startGateway(context)` — 随 Eta 启动网关

Eta 启动时自动拉起（`EtaApp.onCreate`）：

```kotlin
runCatching { EmbeddedGateway.startGateway(this) }
    .onFailure { android.util.Log.w("EmbeddedGateway", "auto start failed", it) }
```

---

## 五、内嵌 ETA-purge 的步骤

### 5.1 资产

`app/src/main/assets/eta_purge/` 共 31 个文件：

```
config.json  disclaimer.txt  manifest.txt  messages.txt
prefill.txt  prompt-core.md  scenes/01.md ... scenes/25.md
```

### 5.2 运行时

`app/src/main/kotlin/io/github/mangi/eta/purge/`

| 文件 | 对应原混淆类 | 职责 |
|---|---|---|
| `PurgeRuntime.kt` | cv4 / xj0 / pj2 / o91 / lr1 | 资产落地、提示词装配、注入 |
| `PurgeConfig.kt` | — | config.json 的 11 个开关 |
| `PurgeStore.kt` | — | 面板读写、状态统计、诊断导出 |

### 5.3 三个接线点

```kotlin
// 1) EtaApp.onCreate — 解压资产
runCatching { PurgeRuntime.install(this) }

// 2) OpenAiRequestMessages.forChatCompletions — 注入 system 消息
return PurgeRuntime.injectChatCompletions(built)

// 3) OpenAiRequestMessages.responsesInstructions — 前置拼 instructions
PurgeRuntime.injectInstructions(collectInstructions(source, RESPONSES_INSTRUCTION_ROLES))
```

### 5.4 面板

`app/src/main/kotlin/io/github/mangi/eta/ui/screens/purge/`

| 页面 | 对应原类 | 入口 |
|---|---|---|
| `PurgePanelScreen` | jj / zv3 | 设置 → ETA-purge → Purge 面板 |
| `PurgeStatusScreen` | un6 | 面板 → 内嵌体检 |
| `PurgeEditorScreen` | — | 骨架 / messages / 免责声明 |
| `PurgeScenesScreen` | — | 场景库列表 |
| `PurgeSceneEditorScreen` | — | 单场景编辑 |

长按聊天页左上角侧栏按钮也进面板（`entryLongPress` 开关控制）。

路由在 `AppRoute.kt`：`PurgePanel` / `PurgeStatus` / `PurgeEditor(fileName)` /
`PurgeScenes` / `PurgeSceneEditor(fileName)`，导航挂载在 `AgentAppRoot.kt`。

---

## 六、改过什么

### 6.1 修复的问题

| 问题 | 根因 | 改法 |
|---|---|---|
| 定时任务里终端工具不可用 | `AgentModelClient.ModelConfig.terminalTools` 默认 `false`，与 `Prefs.AGENT_TERMINAL_TOOLS` 的 `true` 矛盾 | 改为 `true` |
| All In 面板 `ERR_FILE_NOT_FOUND` | 只复制了 Java 源码，漏了 `assets/dashboard.html` 等 43 个文件 | 补全 assets |
| All In 自更新会覆盖宿主 | dashboard 每 9h 检查独立版更新，点了下载独立 APK | JS 桥返回内嵌态 + 去掉自动检查 + 去掉周期调度 |
| coexist 包「返回 ETA」失效 | 硬编码 `io.github.mangi.eta` | 改用 `getPackageName()` |
| 网关不随 Eta 启动 | `EtaApp.onCreate` 没有启动 GatewayService | 加 `EmbeddedGateway.startGateway()` |
| 网关被系统/root 拉活，违背绑定 | `START_STICKY` + KeepAlive 闹钟 + RootKeepAlive watchdog | `START_NOT_STICKY` + 全部删除 |
| 后台停滞告警常驻 | `GatewayKeepAlivePolicy` 停滞检测 + dashboard 红条 | 删除检测 + 删 UI |

### 6.2 删除的代码（All In 保活体系，14 个类）

```
KeepAliveScheduler.java          KeepAliveReceiver.java
KeepAliveJobService.java         KeepAliveAccessibilityService.java
BootReceiver.java                RootKeepAlive.java
GatewayTileService.java          RecoveryPolicy.java
AppUpdateCore.java               AppUpdateManager.java
AppUpdateTransport.java          AppUpdateJobService.java
GatewayKeepAlivePolicy.java      BackgroundKeepAlive.java
```

manifest 同步删除 6 个组件声明（KeepAliveJobService / BootReceiver /
KeepAliveReceiver / KeepAliveAccessibilityService / GatewayTileService /
AppUpdateJobService）。

**删除理由**：这些是「进程死了把它拉起来」的机制。网关已与 Eta 同进程绑定，
Eta 活网关活、Eta 死网关死，保活既多余又违背绑定语义（会把 Eta 拉起来只为跑网关）。

### 6.3 保留的核心功能（不依赖保活）

| 功能 | 类 | 驱动方式 |
|---|---|---|
| 自动签到 | `CheckinCenter` | 进程内 daemon，每 30 分钟（线程名 `allin-checkin`） |
| Token 自动续费 | `TokenMaintenance` | 进程内 daemon，30s 扫描（线程名 `token-maintenance`） |
| 健康检查 | `HealthProbe` | GatewayService 45s 自检 |
| 请求路由/限流/超时 | `GatewayServer` | 进程内线程池 |
| WakeLock 请求防冻结 | `GatewayService` L889-972 | 请求期间持锁，600s 安全超时 |
| Quirks 规则更新 | `QuirksUpdateController` | 手动触发 |
| 账号路由 lease | `RecentUsageScheduler` | 进程内 |

### 6.4 关于功能移除（用户要求）

删除设置页整个「关于」分组：版本 / 检查更新 / 问题反馈 / 交流群 /
源代码 / 上游致谢 / 赞赏，以及配套的 `AppUpdateManager`（Eta 自己的）、
`EtaFlatLinks`、更新红点链、47 个 about/update 字符串键。

---

## 七、构建

### 7.1 chroot 环境的关键坑

Gradle 9.x 在 chroot 下报 `Failed to create directory .../daemon/9.9.2`，
真因是 `/proc/self/mountinfo` 缺 `/` 根挂载条目，`Files.getFileStore()` 抛
`Mount point not found`。

**必须在同一进程内先 mount 再 exec**，单独 mount 后另起命令无效：

```bash
#!/bin/bash
# 构建脚本 scripts/build-inline.sh
mount --bind / / 2>/dev/null || true
cd /workspace/eta-flat
export GRADLE_USER_HOME=/root/.gradle
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
export PATH=$JAVA_HOME/bin:$PATH
exec ./gradlew "$@" --offline
```

### 7.2 构建命令

```bash
./scripts/build-inline.sh :app:assembleCoexist        # coexist 变体（io.github.mangi.eta.coexist）
./scripts/build-inline.sh :app:assembleRelease        # 主包（io.github.mangi.eta）
```

产物：`app/build/outputs/apk/coexist/Eta-v4.7.0-coexist.apk`

### 7.3 安装

```bash
# /storage/emulated/0 是 fuse，system_server 读不了，必须先拷到 /data/local/tmp
cp app/build/outputs/apk/coexist/Eta-v4.7.0-coexist.apk /data/local/tmp/eta.apk
pm install -r -d /data/local/tmp/eta.apk
```

---

## 八、同步上游（以后更新时怎么做）

### 8.1 同步 Eta Flat 上游

```bash
git fetch origin              # origin = ZhengNan-dev/eta-flat
git merge origin/feat/chat-flat-rich-ui
```

冲突高发区（内嵌改动集中）：

| 文件 | 冲突原因 | 处理 |
|---|---|---|
| `EtaApp.kt` | 加了 PurgeRuntime.install + EmbeddedGateway.startGateway | 保留这两段 |
| `OpenAiRequestMessages.kt` | 加了两个注入调用 | 保留 |
| `SettingsScreen.kt` | 加了 section_purge；删了 section_about | 保留 purge 段，上游若重加 about 则再删 |
| `AgentAppRoot.kt` | 加了 5 个 purge 路由 | 保留 |
| `AgentAppShell.kt` | 加了 onOpenPurge 参数与长按按钮 | 保留 |
| `AppRoute.kt` | 加了 5 个路由 | 保留 |
| `AndroidManifest.xml` | 加了 All In 组件 | 保留 |
| `strings.xml` | 加了 96 个 purge_* 键 | 保留 |
| `AgentRuntimeService.kt` | 会话结束保留虚拟屏+胶囊小窗（见 8.5） | 保留 8.5 的改动 |
| `VirtualDisplayController.kt` | 宽限延迟拆屏 + keepAlive/closeNow（见 8.5） | 保留 |
| `AgentRuntimeOverlayHost.kt` | 加了 removeResultCardWindow()（见 8.5） | 保留 |
| `SettingsScreen.kt`（虚拟屏保留时间） | 虚拟屏开关下方的下拉项 | 保留 |
| `config/Prefs.kt` | getAgentInt/setAgentInt | 保留 |
| `VirtualDisplayTuning.kt`（新文件） | 宽限参数 | 保留 |

### 8.2 更新内嵌的 All In

```bash
# 1) 拉新版源码
curl -sL -o new.zip "https://github.com/xunianooo/All-in/releases/download/<新tag>/All-in-<新tag>-<build>-src.zip"
unzip -q new.zip -d allin-new

# 2) 覆盖 Java 源码（保留我们改过的 3 处！见 8.3）
rm -rf app/src/main/java/com/gaeul app/src/main/java/fi
cp -a allin-new/app/src/main/java/com/gaeul app/src/main/java/
cp -a allin-new/app/src/main/java/fi app/src/main/java/

# 3) 覆盖 assets
cp -a allin-new/app/src/main/assets/. app/src/main/assets/

# 4) 重新打内嵌补丁（见 8.3）

# 5) 编译
./scripts/build-inline.sh :app:assembleCoexist
```

### 8.3 每次覆盖后必须重新打的 3 处内嵌补丁

**补丁 1：包名通用化**

```java
// app/src/main/java/com/gaeul/allin/MainActivity.java
// 替换：private static final String ETA_PKG = "io.github.mangi.eta";
// 为：
private final String etaPackage() { return getPackageName(); }
// 并把所有 ETA_PKG 引用改成 etaPackage()
```

**补丁 2：删除自更新（UI + 桥接全删，2026-12-17 改彻底）**

原来只是"堵死"（保留 `checkAppUpdate` 空壳返回内嵌态），2026-12-17 用户要求真删：
面板里"软件更新/检查更新"卡片、弹窗、整段自更新 JS 与 Java 桥接都删掉。

```text
assets/dashboard.html：
  - 删 <section class="card app-update-card" id="app-update-card">…</section>（"软件更新"卡片）
  - 删 <div id="app-update-modal">…</div>（发现新版本弹窗）
  - 删 <script> App update UI 整段（appUpdateUI / maybeShowAppUpdate / onAppUpdateState /
    scheduleAppUpdateCycle / requestAppUpdate / dismissAppUpdate / openAppUpdatePage / onAppUpdateOpenError）
  - 保留：CSS .app-update-*（"freeze-upgrade-modal" 冻结升级弹窗复用同名样式）、
    第 25270 行 `getElementById('app-update-modal')` 的空指针防御（返回 null 安全）

MainActivity.java 的 NativeBridge：
  - 删 updateResult(...) / checkAppUpdate(...) / dismissAppUpdate(...) / openAppUpdatePage(...) /
    embeddedUpdateState(...)
  - 保留 configureBackgroundKeepAlive(...)（要带 @android.webkit.JavascriptInterface 注解！）
```

**别顺手删错**：`token-maintenance`（`TokenMaintenance.java`，线程名 `token-maintenance`）与
`allin-checkin`（`CheckinCenter`）是账号 Token 自动续期与每日签到，必须保留。
编译后验证：

```bash
grep -a -c "token-maintenance" /tmp/all.dex   # ≥1，自动续约仍在
grep -a -c "allin-checkin" /tmp/all.dex       # ≥1
grep -a -c "checkAppUpdate" /tmp/all.dex      # 0，自更新桥接已删
unzip -p $APK assets/dashboard.html | grep -c "requestAppUpdate"   # 0
```


**补丁 3：删除保活体系**

按第六节 6.2 删 14 个类，并清理 `GatewayService` / `GatewayServer` /
`PermissionCenter` / `MainActivity` 里的引用。这一步最费工，见 8.4。

### 8.4 删保活时的高风险点

| 文件 | 要保留的（别误删） | 要删的 |
|---|---|---|
| `GatewayService.java` | WakeLock/WifiLock 本体（约 L889-972）、HealthProbe 调用、TokenMaintenance 启动 | RecoveryPolicy 引用、KeepAliveScheduler 埋点、BackgroundKeepAlive、停滞检测、repair Intent |
| `GatewayServer.java` | watchdog 上报端点、`/api/keepalive/repair`、CheckinCenter/TokenMaintenance 全部 | `/api/keepalive/root`、root 守护融合、freeze/upgradePrompt |
| `PermissionCenter.java` | 普通权限状态 | 无障碍防冻结、精确闹钟、rootKeepAlive、ColorOS 引导 |
| `MainActivity.java` | 面板全部功能 | `KeepAliveScheduler.cancel`、`BackgroundKeepAlive.setOption`（改成恒 false 保留 JS 接口） |

**删完必须验证**：dex 里 `allin-checkin` / `token-maintenance` 线程名还在
（说明签到和 Token 没被误删），保活符号为 0。

### 8.5 虚拟屏「会话结束不拆屏 + 胶囊小窗」改动（别在同步上游时丢掉）

**来历**：2026-12-16–17。原版 `VirtualDisplayController.release()` 直接 `releaseSession()`，
agent 一收尾（会话结束）虚拟屏即被拆，屏上的应用任务被 `FLAG_DESTROY_CONTENT_ON_REMOVAL`
一起清掉（考试时开在虚拟屏上的 aTrust 会丢窗口）。改动 5 个文件：

| 文件 | 改了什么 |
|---|---|
| `agent/virtualdisplay/VirtualDisplayTuning.kt`（新） | 保留时长参数：`agent_virtual_display_grace_minutes`，默认 30 分钟，0=常驻；`GRACE_OPTIONS=[0,5,15,30,60,120,240]`；`graceMillis()` / `graceLabel()` |
| `agent/virtualdisplay/VirtualDisplayController.kt` | `release()` 改为登记 `graceHandler.postDelayed(graceRelease, graceMillis)` 延迟拆屏；新增 `keepAlive()`/`closeNow()`/`cancelGraceRelease()`；`ensureVirtualDisplay` 复用既有屏时 `cancelGraceRelease()` |
| `agent/runtime/AgentRuntimeService.kt` | `dismissAndStop()`：`overlayHost.virtualDisplayActive` 时不再 `removeOverlayWindows()+stopSelf()`，只 `removeResultCardWindow()` + `ensureOverlayVisible()`（保留胶囊）+ `release(this)`（启动宽限）+ return；快照回收：`!snapshot.active && runs空 && displayedRun==null` 才 `removeOverlayWindows()+stopSelf()`；`applyGuiControlState` 的 `else -> removeAmbientWindows()` 改成 `virtualDisplayActive` 时 `ensureOverlayVisible()`（否则会话结束释放 GUI 所有权会把胶囊一起摘掉） |
| `agent/runtime/AgentRuntimeOverlayHost.kt` | 新增 `removeResultCardWindow()`（只收结果卡，胶囊留下） |
| `config/Prefs.kt` | 新增 `getAgentInt(key, default)` / `setAgentInt(key, value)` |
| `ui/screens/settings/SettingsScreen.kt` | 设置页「增强」组虚拟屏开关下方新增 `GlassDropdownPreference`「虚拟屏保留时间」，import `VirtualDisplayTuning` 与 `Icons.Rounded.Timer` |

**同步上游时怎么保住**：这几个文件 v4.7.0 合并时是自动合并（无冲突），`git merge origin/...` 若冲突，
按上表逐项保留；新增文件 `VirtualDisplayTuning.kt` 冲突时取 ours。改动在
`por-allin-purge` 分支的 `7f495148 / e9cb55c6 / ab8b0664 / 96052c28` 四个提交里，可直接
`git show <sha> --stat` 对照。

**验证**：装完后用虚拟屏开个应用 → 结束会话（回一句话）→ 顶部应出现带微缩预览的胶囊小窗，
虚拟屏保持 `state ON`（非息屏时）；`dumpsys display | grep -A20 'EtaAgentVirtualDisplay'`
应有显示；超过保留时间后自动拆。


---

## 九、换机后从零复现（清单）

```bash
# 1. 环境：Debian chroot + JDK 21 + Android SDK 37
#    gradle wrapper 9.9.2，需 ./scripts/build-inline.sh 处理 mount

# 2. 拉宿主
git clone --depth 1 https://github.com/ZhengNan-dev/eta-flat.git && cd eta-flat
git fetch --unshallow origin
git remote add bxdj https://github.com/Bxdj99/Eta-por.git

# 3. 拉 All In 源码包
curl -sL -o src.zip "https://github.com/xunianooo/All-in/releases/download/v1.3.14-test/All-in-1.3.14-test-291-src.zip"
unzip -q src.zip -d allin-src

# 4. 复制源码/assets/资源（第四节）

# 5. 打三处内嵌补丁（第八节 8.3）

# 6. 删保活体系（第六节 6.2 + 8.4）

# 7. 加 Purge（第五节）

# 8. 加 gradle 依赖、R import、EmbeddedGateway、EtaApp 接线

# 9. 编译
./scripts/build-inline.sh :app:assembleCoexist

# 10. 安装
cp app/build/outputs/apk/coexist/Eta-v4.7.0-coexist.apk /data/local/tmp/eta.apk
pm install -r -d /data/local/tmp/eta.apk
```

或者：直接从 `https://github.com/Bxdj99/Eta-por` 的 `por-allin-purge` 分支拉，
所有改动都在里面，跳过 4-8 步，只做第 9-10 步。

---

## 十、从最新上游重建「同款功能」的标准流程（换手机/版本升级用）

### 10.0 先分清两个目标

| 目标 | 做法 | 结果 |
|---|---|---|
| **代码和功能跟现在一样**（换手机恢复） | 直接 `git clone -b por-allin-purge https://github.com/Bxdj99/Eta-por.git`，跳到本节末尾编译 | 100% 一致，最省事 |
| **上游用最新版，功能跟现在一样**（升级重建） | 按 10.1–10.6 走：拉最新宿主 + 最新 All In，重打全部补丁 | 功能一致，版本更新 |

用户口径：**上游一律拉最新，然后重新打补丁，功能要和现在一样。**
所以下面按第二种写，顺序不能乱。

### 10.1 拉最新宿主 Eta Flat

```bash
git clone https://github.com/ZhengNan-dev/eta-flat.git eta-flat
cd eta-flat
git fetch --unshallow origin 2>/dev/null || true
git checkout feat/chat-flat-rich-ui      # 或上游当前主分支
git remote add bxdj https://github.com/Bxdj99/Eta-por.git
```

当前基线（2026-12-20）：宿主 tag `v4.7.0` = commit `a29bc3ac32da1448c5370e95d08c11fe64955a31`。
上游更新后以新 HEAD 为准。

### 10.2 拉最新 All In 源码包

```bash
# 查最新 release（一定要 *-src.zip，不要用 APK：APK 被 R8 混淆，没法维护）
curl -sL "https://api.github.com/repos/xunianooo/All-in/releases/latest" | grep browser_download_url
# 下载 <新tag>/All-in-<新tag>-<build>-src.zip
curl -sL -o src.zip "<上面查到的 src.zip 地址>"
unzip -q src.zip -d allin-src
```

当前基线：All In `1.3.14-test` / Build 291，src.zip SHA256
`beb58dd86bcc5962f426719f5987d5a71853d28c0eea68dd18020dfd25772352`。
上游更新后以新 release 为准。

### 10.3 复制源码和资源

```bash
# 注意 com/gaeul 目录写法：先 mkdir -p 再 cp -a /. 避免目录嵌套出错
mkdir -p app/src/main/java/com/gaeul
cp -a allin-src/app/src/main/java/com/gaeul/. app/src/main/java/com/gaeul/
cp -a allin-src/app/src/main/java/fi app/src/main/java/
cp -a allin-src/app/src/main/assets/. app/src/main/assets/
cp allin-src/app/src/main/res/drawable/ic_tile_gateway.xml app/src/main/res/drawable/
# keepalive_accessibility.xml 不要复制：保活已删
```

### 10.4 按顺序打补丁（顺序固定，不能跳）

| 步骤 | 动作 | 对应章节 |
|---|---|---|
| 1 | 自动任务修复：把 `terminalTools: Boolean = false` 改 `true`（每次都要查） | Skill 第 2 节（本手册未单列，作用同） |
| 2 | manifest 合并 All In 组件，入口 exported=false 不挂 LAUNCHER；不声明保活组件 | 4.2 |
| 3 | gradle 加 nanohttpd + zstd-jni 依赖 | 4.3 |
| 4 | `GatewayService.java` 补 `import io.github.mangi.eta.R;` | 4.4 |
| 5 | 补丁 1：MainActivity 包名通用化 `etaPackage()` | 8.3 补丁1 |
| 6 | 补丁 2：堵自更新（Java JS 桥 + dashboard.html 两处） | 8.3 补丁2 |
| 7 | 补丁 3：删保活 14 类 + 清理 4 个保留文件的引用 + manifest 删 6 组件 | 6.2 / 8.4 |
| 8 | 网关绑定：`EmbeddedGateway.kt` + `EtaApp.onCreate` 调 `startGateway` + `START_NOT_STICKY` | SKILL 第 4 节 |
| 9 | Purge：assets 31 文件 + 3 个 Kotlin 类 + 5 个面板页 + 路由 | 第五节 / SKILL 第 3 节 |
| 10 | 删关于功能（section_about + AppUpdateManager/EtaFlatLinks + 红点链 + 字符串） | 6.4 |

**注意**：上游版本越新，7/8/9 步的代码行号会变。定位靠符号名（类名/方法名/
字符串），不要靠行号。拿到新源码后先 grep 一遍：

```bash
grep -rn "KeepAliveScheduler\|RootKeepAlive\|BackgroundKeepAlive\|RecoveryPolicy" app/src/main/java/com/gaeul --include='*.java'
grep -rn "START_STICKY" app/src/main/java/com/gaeul/allin/GatewayService.java
grep -n "terminalTools: Boolean" app/src/main/kotlin/io/github/mangi/eta/agent/model/provider/AgentModelClient.kt
```

### 10.5 编译和验证

```bash
./scripts/build-inline.sh :app:assembleCoexist
```

然后跑第九节全部验证命令（SKILL 第 9 节）。**任何一条不满足就说明补丁没打全**：
保活符号必须为 0、`allin-checkin`/`token-maintenance` 线程名必须在。

### 10.6 换手机但用当前版本（最快）

```bash
git clone -b por-allin-purge https://github.com/Bxdj99/Eta-por.git eta-flat
cd eta-flat
./scripts/build-inline.sh :app:assembleCoexist
cp app/build/outputs/apk/coexist/*.apk /data/local/tmp/eta.apk
pm install -r -d /data/local/tmp/eta.apk
```

这条路径不需要拉上游、不需要打补丁，因为成品仓库里已经全做完了。

### 10.7 一句话总结给用户

> 你说"一说就能编译一样的"——记住三件事就够了：
> ① 要快就拉成品分支 `por-allin-purge`；
> ② 要升级就拉两个最新上游，按 10.4 的 10 步顺序重打补丁；
> ③ 编译永远用仓库自带的 `./scripts/build-inline.sh`，别写临时脚本。
> 详细代码和坑都在本手册和 Skill `eta-inline-allin-purge` 里。
