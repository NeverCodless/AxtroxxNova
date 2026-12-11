#!/usr/bin/env python3
"""从 CHANGELOG.md 生成 dist/release-notes.md（供 release.sh / release.py 使用）。

用法：python3 scripts/make_notes.py
"""
import io
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CHANGELOG = os.path.join(ROOT, "CHANGELOG.md")
OUT = os.path.join(ROOT, "dist", "release-notes.md")
JAR = os.path.join(ROOT, "dist", "AxtroxxForge-B20.0-forge.1.jar")
MANAGER = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients",
                       "module", "api", "manager", "ModuleManager.java")


def main() -> None:
    text = io.open(CHANGELOG, encoding="utf-8").read()
    parts = [x for x in re.split(r"(?m)^## ", text) if re.match(r"\d{4}-\d{2}-\d{2}", x)]
    latest = parts[0].rstrip() if parts else ""
    prev = parts[1].rstrip() if len(parts) > 1 else ""
    modules = len(re.findall(r"this\.register\(", io.open(MANAGER, encoding="utf-8").read()))
    size = os.path.getsize(JAR) if os.path.isfile(JAR) else 0
    body = (
        "Axtroxx Forge 1.8.9 · B20.0-forge.1\n\n"
        f"## 构建信息\n- 模块：{modules} 个\n"
        + (f"- 产物：AxtroxxForge-B20.0-forge.1.jar（{size:,} B）\n" if size else "")
        + "- 微软登录需 AXTROXX_MS_CLIENT_SECRET 环境变量\n\n"
        "## 本次更新\n## " + latest + "\n\n## 上一轮\n## " + prev
        + "\n\n完整历史见附件 CHANGELOG.md。\n"
    )
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    io.open(OUT, "w", encoding="utf-8").write(body)
    print(f"wrote {OUT} ({len(body)} bytes)")


if __name__ == "__main__":
    main()
