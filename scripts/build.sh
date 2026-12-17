#!/usr/bin/env bash
# 给外部使用者的通用构建脚本（**不用 --offline，首次会自动下载依赖**）
#
# 用法：
#   ./scripts/build.sh                    # 默认出 coexist 变体（包名 io.github.mangi.eta.coexist）
#   ./scripts/build.sh :app:assembleRelease
#   JAVA_HOME=/path/to/jdk-25 ./scripts/build.sh
#
# 前置条件（缺一不可，详见仓库根目录 BUILD.md）：
#   1. JDK 25（项目 sourceCompatibility/targetCompatibility = 25）
#   2. Android SDK：platform android-37、build-tools 37.x
#   3. 可选：NDK 不需要（jniLibs 里是预编译 so，不参与源码编译）
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$PROJECT_ROOT"

# ---- 1. Android SDK：local.properties 优先，其次环境变量，最后探测常见位置 ----
if [ ! -f local.properties ]; then
    for sdk in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" \
               "$HOME/Android/Sdk" "$HOME/Library/Android/sdk" /opt/android-sdk /usr/lib/android-sdk; do
        if [ -n "$sdk" ] && [ -d "$sdk/platforms" ]; then
            echo "sdk.dir=$sdk" > local.properties
            echo "[build] 已生成 local.properties → sdk.dir=$sdk"
            break
        fi
    done
fi
if [ ! -f local.properties ]; then
    echo "[build] ✗ 找不到 Android SDK。请手动创建 local.properties，内容：sdk.dir=/你的/sdk/路径" >&2
    exit 1
fi

# ---- 2. JDK：必须 25 ----
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
    for c in /usr/lib/jvm/java-25-openjdk-arm64 /usr/lib/jvm/java-25-openjdk-amd64 \
             /usr/lib/jvm/java-25-openjdk /Library/Java/JavaVirtualMachines/jdk-25.jdk/Contents/Home; do
        if [ -x "$c/bin/java" ]; then export JAVA_HOME="$c"; break; fi
    done
fi
export JAVA_HOME
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
    echo "[build] ✗ 找不到 JDK 25，请安装后设置 JAVA_HOME。当前 java: $(command -v java || echo 无)" >&2
    exit 1
fi
export PATH="$JAVA_HOME/bin:$PATH"
echo "[build] JDK: $("$JAVA_HOME/bin/java" -version 2>&1 | head -1)"
echo "[build] SDK: $(grep -oE 'sdk\.dir=.*' local.properties)"

TASK="${1:-:app:assembleCoexist}"
echo "[build] task=$TASK"
# 注意：这里不加 --offline，首次构建需要联网拉依赖
exec ./gradlew "$TASK"
