#!/usr/bin/env bash
# 每轮构建/发布收尾清理：只保留最新版本产物。
# 用法：scripts/clean_artifacts.sh [保留版本号，默认读 gradle.properties]
# 规则：build/libs、build/intermediates、dist 里除最新版外的 jar 全删。
set -euo pipefail
cd "$(dirname "$0")/.."

KEEP="${1:-$(grep -E '^version\s*=' gradle.properties | head -1 | cut -d= -f2 | tr -d '[:space:]')}"
echo "保留版本: $KEEP"

for d in build/libs build/intermediates dist; do
  [ -d "$d" ] || continue
  find "$d" -maxdepth 1 -name 'Axtroxx*.jar' ! -name "Axtroxx*-${KEEP}*" -print -delete
done

echo "--- 清理后 ---"
du -sh build dist 2>/dev/null || true
ls build/libs dist 2>/dev/null || true
