#!/usr/bin/env bash
# 把最新构建产物与更新日志发布/刷新到 GitHub Release。
# 依赖：gh 已安装并完成 `gh auth login`。
set -euo pipefail
cd "$(dirname "$0")/.."

TAG="${TAG:-B20.0-forge.1}"
TITLE="${TITLE:-Axtroxx Forge B20.0-forge.1}"
JAR="dist/AxtroxxForge-B20.0-forge.1.jar"
NOTES="dist/release-notes.md"

[ -f "$JAR" ] || { echo "缺少 $JAR，请先构建并复制到 dist/"; exit 1; }
[ -f "$NOTES" ] || { echo "缺少 $NOTES"; exit 1; }
command -v gh >/dev/null || { echo "未安装 gh：先安装 GitHub CLI"; exit 1; }
gh auth status >/dev/null 2>&1 || { echo "未登录：先执行 gh auth login"; exit 1; }

if gh release view "$TAG" >/dev/null 2>&1; then
  gh release edit "$TAG" --title "$TITLE" --notes-file "$NOTES"
  gh release upload "$TAG" "$JAR" "dist/CHANGELOG.md" --clobber
else
  gh release create "$TAG" "$JAR" "dist/CHANGELOG.md" --title "$TITLE" --notes-file "$NOTES"
fi
echo "Release $TAG 已同步。"
