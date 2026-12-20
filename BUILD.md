# 编译说明（拿到源码就能出包）

本仓库是 **Eta Flat**（包名 `io.github.mangi.eta`）的衍生分支，默认分支 `por-allin-purge` 包含
全部内嵌改动（All In 网关 + ETA-purge + 虚拟屏宽限保留），**拉下来即可直接编译**。

- 上游原项目：<https://github.com/ZhengNan-dev/eta-flat>（原作者 <https://github.com/Mangi-11/Eta>）
- 许可：**GNU GPL v3.0**（见 [LICENSE](LICENSE)），分发编译产物同样受 GPLv3 约束
- 本仓库**不提供 APK 下载**，只托管源码与构建脚本

---

## 一、环境要求（缺一不可）

| 项 | 版本 | 说明 |
|---|---|---|
| **JDK** | **25**（必须） | `app/build.gradle.kts` 里 `sourceCompatibility = JavaVersion.VERSION_25` |
| **Android SDK** | **platform android-37**、**build-tools 37.x** | `compileSdk 37.2 / targetSdk 37 / minSdk 34` |
| **Gradle** | 9.9.2 | 仓库自带 wrapper，无需单独装 |
| **AGP / Kotlin** | 9.5.2 / 2.4.21 | 见 `gradle/libs.versions.toml` |
| NDK | **不需要** | `app/src/main/jniLibs/arm64-v8a/*.so` 是预编译库，不参与源码编译 |

> 只支持 **arm64-v8a** 单 ABI（`abiFilters += "arm64-v8a"`）。

## 二、三步出包

```bash
git clone -b por-allin-purge https://github.com/Bxdj99/Eta-por.git eta-flat
cd eta-flat

# 1) 生成本地配置（二选一）
echo "sdk.dir=/你的/Android/Sdk" > local.properties     # 或 export ANDROID_HOME=/你的/Android/Sdk
export JAVA_HOME=/你的/jdk-25

# 2) 编译（脚本会自动探测 JDK/SDK，首次会联网拉依赖）
./scripts/build.sh                      # 等价 :app:assembleCoexist
# 也可直接：./gradlew :app:assembleCoexist
```

产物：

```
app/build/outputs/apk/coexist/Eta-v4.7.0-coexist.apk     # 包名 io.github.mangi.eta.coexist
```

### 常用变体

| 命令 | 包名 | 用途 |
|---|---|---|
| `:app:assembleCoexist` | `io.github.mangi.eta.coexist` | **推荐**，可与官方版共存 |
| `:app:assembleRelease` | `io.github.mangi.eta` | 主线包名 |
| `:app:assembleDebug` | `io.github.mangi.eta.dev` | 调试，不混淆 |

## 三、签名

- **不配签名也能出包**：`release` 找不到签名配置会**回退 debug 签名**（可直接安装）。
- 想用正式签名，二选一：

```properties
# 方式 A：仓库根目录放 keystore.properties（已被 .gitignore 忽略，不会误提交）
storeFile=/绝对路径/your.jks
storePassword=xxxx
keyAlias=xxxx
keyPassword=xxxx
```

```bash
# 方式 B：环境变量
export ETA_RELEASE_STORE_FILE=/绝对路径/your.jks
export ETA_RELEASE_STORE_PASSWORD=xxxx
export ETA_RELEASE_KEY_ALIAS=xxxx
export ETA_RELEASE_KEY_PASSWORD=xxxx
```

## 四、安装

```bash
adb install -r -d app/build/outputs/apk/coexist/Eta-v4.7.0-coexist.apk
```

> 签名与已装版本不一致时必须先卸载（或设备已核心破解）。`-d` 允许版本号回退。

## 五、常见问题

| 现象 | 原因 / 处理 |
|---|---|
| `Unsupported class file major version` / Java 版本报错 | JDK 不是 25。`java -version` 确认，`JAVA_HOME` 指向 JDK 25 |
| `Failed to find target with hash string 'android-37'` | SDK 没装 platform 37，用 sdkmanager 装 `platforms;android-37`、`build-tools;37.0.0` |
| 首次构建卡住/超时 | 需要联网下载依赖（AGP、Kotlin、AndroidX）。国内可给 Gradle 配代理 |
| 只想出包不想折腾环境 | 用 Android Studio 打开本目录，SDK/JDK 按上表配好后直接 Build APK |
| `SDK location not found` | 缺 `local.properties`，见第二节 |

## 六、代码结构提示

- 宿主（Eta Flat 本体）：`app/src/main/kotlin/io/github/mangi/eta/`
- 内嵌 All In（同进程 Java 源码）：`app/src/main/java/com/gaeul/allin/`
- 内嵌 ETA-purge：`app/src/main/assets/eta_purge/` + `app/src/main/kotlin/io/github/mangi/eta/purge/`
- 虚拟屏（含「会话结束宽限保留 + 胶囊小窗」）：`app/src/main/kotlin/io/github/mangi/eta/agent/virtualdisplay/`
  - 参数：`VirtualDisplayTuning.kt`（`agent_virtual_display_grace_minutes`，默认 30 分钟，0=常驻）
- 详细的内嵌移植/上游同步手册（含每个补丁的来龙去脉）：[`docs/INLINE-PORT.md`](docs/INLINE-PORT.md)

## 七、二次开发须知

1. **All In 源码改动后必须重打三处补丁**（包名通用化、删除自更新、删除保活体系），
   否则内嵌版会出现「返回 ETA 失效」「自动下载独立 APK 覆盖宿主」等问题。详见 `docs/INLINE-PORT.md` 第八节。
2. **账号 Token 自动续约**依赖 `com.gaeul.allin.TokenMaintenance`（线程名 `token-maintenance`），
   删任何"保活"代码时**不要连它一起删**；每日签到在 `CheckinCenter`（线程名 `allin-checkin`）。
3. 同步上游 `ZhengNan-dev/eta-flat` 时，冲突高发文件清单在 `docs/INLINE-PORT.md` 8.1，
   虚拟屏改动要保留，见 8.5。
