#!/usr/bin/env bash
# 把最新构建产物与更新日志发布/刷新到 GitHub Release。
# 依赖：gh 已安装并完成 `gh auth login`。
set -euo pipefail
cd "$(dirname "$0")/.."

TAG="${TAG:-$(python3 scripts/version.py)}"
TITLE="${TITLE:-Axtroxx Forge $TAG}"
JAR="dist/$(python3 scripts/version.py jar)"
NOTES="dist/release-notes.md"

[ -f "$JAR" ] || { echo "缺少 $JAR，请先构建并复制到 dist/"; exit 1; }
python3 scripts/make_notes.py
[ -f "$NOTES" ] || { echo "缺少 $NOTES"; exit 1; }
if ! command -v gh >/dev/null || ! gh auth status >/dev/null 2>&1; then
  if [ -n "${GITHUB_TOKEN:-}${GH_TOKEN:-}" ]; then
    exec python3 scripts/release.py
  fi
  echo "gh 不可用且未设置 GITHUB_TOKEN：要么 gh auth login，要么导出 PAT 后重试"; exit 1
fi

if gh release view "$TAG" >/dev/null 2>&1; then
  gh release edit "$TAG" --title "$TITLE" --notes-file "$NOTES"
  gh release upload "$TAG" "$JAR" "dist/CHANGELOG.md" --clobber
else
  gh release create "$TAG" "$JAR" "dist/CHANGELOG.md" --title "$TITLE" --notes-file "$NOTES"
fi
echo "Release $TAG 已同步。"
