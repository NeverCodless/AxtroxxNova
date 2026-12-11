#!/bin/bash
# Axtroxx 客户端启动脚本（macOS + JDK21）
# 关键点：libs/patch 必须排在 classpath 最前面，
# 它替换了 LWJGL2 的 Display.setResizable（原生实现会触发 AppKit 主线程断言直接崩溃）。
cd "$(dirname "$0")" || exit 1

JAVA="${JAVA:-/Library/Java/JavaVirtualMachines/zulu-21.jdk/Contents/Home/bin/java}"

exec "$JAVA" -Xmx2G -Xms512M \
  -Daxtroxx.gameDir=run \
  -Daxtroxx.auth.username="${AXTROXX_USER:-Player}" \
  -Djava.library.path=run/natives \
  -cp "libs/patch:build/dist/axtroxx-client.jar:libs/libraries.jar" \
  Start
