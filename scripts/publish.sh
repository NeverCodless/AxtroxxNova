#!/usr/bin/env bash
# 一键发布：构建 → 校验 → 刷新 dist → 提交推送 → 打 tag → 发/刷 Release。
# 用法：scripts/publish.sh "提交信息"
# Release 需要 gh 已登录，或设置 GITHUB_TOKEN。
set -euo pipefail
cd "$(dirname "$0")/.."

MSG="${1:-Update build}"
TAG="${TAG:-B20.0-forge.1}"
JAR="dist/AxtroxxForge-B20.0-forge.1.jar"

export JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home}"
./gradlew bundleForgeJar --no-daemon
cp build/libs/AxtroxxForge-B20.0-forge.1.jar "$JAR"
cp CHANGELOG.md dist/CHANGELOG.md
python3 scripts/make_notes.py
python3 scripts/check_jar.py "$JAR"

git add -A
if ! git diff --cached --quiet; then
  git commit -m "$MSG"
fi
git push origin main
git tag -f -a "$TAG" -m "Axtroxx Forge $TAG" HEAD
git push -f origin "$TAG"

if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  scripts/release.sh
elif [ -n "${GITHUB_TOKEN:-}${GH_TOKEN:-}" ]; then
  python3 scripts/release.py
else
  echo "提示：未检测到 gh/PAT，跳过 Release；之后可执行 scripts/release.sh。"
fi
