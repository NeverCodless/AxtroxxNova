#!/usr/bin/env bash
# 每轮构建：读版本 → 构建 → 校验 → 刷新 dist → 本地提交 → 清理旧产物。
# 只有大版本迭代（小版本号满 10 进 1）才 push GitHub / 打 tag / 发 Release：
#   scripts/publish.sh "提交信息"          # 本轮：构建 + 本地 commit，不 push
#   PUSH=1 scripts/publish.sh "提交信息"   # 大版本轮：额外 push main + tag + Release
set -euo pipefail
cd "$(dirname "$0")/.."

MSG="${1:-Update build}"
VERSION="$(python3 scripts/version.py)"
JAR_NAME="$(python3 scripts/version.py jar)"
JAR="dist/$JAR_NAME"
TAG="$VERSION"

export JAVA_HOME="${JAVA_HOME:-/Library/Java/JavaVirtualMachines/zulu-17.jdk/Contents/Home}"
./gradlew bundleForgeJar --no-daemon
cp "build/libs/$JAR_NAME" "$JAR"
cp CHANGELOG.md dist/CHANGELOG.md
python3 scripts/make_notes.py
python3 scripts/check_jar.py "$JAR"

git add -u
git add src scripts CHANGELOG.md gradle.properties 2>/dev/null || true
if ! git diff --cached --quiet; then
  git commit -m "$MSG"
fi

if [ "${PUSH:-0}" != "1" ]; then
  echo "已本地提交 $VERSION。小版本未满 10，本轮不推送 GitHub。"
  scripts/clean_artifacts.sh "$VERSION"
  exit 0
fi

git push origin main
if git rev-parse -q --verify "refs/tags/$TAG" >/dev/null; then
  echo "tag $TAG 已存在，跳过创建（不覆盖已发布 tag）"
else
  git tag -a "$TAG" -m "Axtroxx Forge $TAG" HEAD
  git push origin "$TAG"
fi

if command -v gh >/dev/null 2>&1 && gh auth status >/dev/null 2>&1; then
  scripts/release.sh
elif [ -n "${GITHUB_TOKEN:-}${GH_TOKEN:-}" ]; then
  python3 scripts/release.py
else
  echo "提示：未检测到 gh/PAT，跳过 Release；之后可执行 scripts/release.sh。"
  scripts/clean_artifacts.sh "$VERSION"
  exit 0
fi

# 已发布的产物从本地删除，只保留 build/libs 里的最新 jar
scripts/clean_artifacts.sh "$VERSION"
rm -f "$JAR"
echo "已清理本地产物，只保留 build/libs/$JAR_NAME"
