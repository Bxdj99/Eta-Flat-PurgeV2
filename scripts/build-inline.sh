#!/bin/bash
# 内嵌版一键构建脚本（随仓库分发，换机后直接 ./scripts/build-inline.sh :app:assembleCoexist）
# 解决：chroot 下 /proc/self/mountinfo 缺 "/" 根条目，Gradle 9.x Files.getFileStore()
# 抛 "Mount point not found" —— 必须在同进程内先 mount --bind / / 再 exec gradlew。
set -euo pipefail
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$PROJECT_ROOT"

# 修根挂载条目（失败不致命，有些环境根条目本就存在）
mount --bind / / 2>/dev/null || true

# SDK 路径：优先 local.properties，其次环境变量，最后探测常见位置
if [ ! -f local.properties ]; then
    for sdk in /workspace/android-sdk /opt/android-sdk "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" /usr/lib/android-sdk; do
        if [ -n "$sdk" ] && [ -d "$sdk/platforms" ]; then
            echo "sdk.dir=$sdk" > local.properties
            break
        fi
    done
fi

# JDK：优先项目 toolchain 要求的版本
if [ -z "${JAVA_HOME:-}" ] || [ ! -x "$JAVA_HOME/bin/java" ]; then
    for c in /usr/lib/jvm/java-25-openjdk-arm64 /usr/lib/jvm/java-21-openjdk-arm64 \
             /usr/lib/jvm/java-25-openjdk-aarch64 /usr/lib/jvm/java-21-openjdk-aarch64 \
             /usr/lib/jvm/default-java; do
        if [ -x "$c/bin/java" ]; then export JAVA_HOME="$c"; break; fi
    done
fi
export JAVA_HOME
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/root/.gradle}"
export PATH="$JAVA_HOME/bin:$PATH"

TASK="${1:-:app:assembleCoexist}"
echo "[build] JAVA_HOME=$JAVA_HOME  task=$TASK"
exec ./gradlew "$TASK" --offline
