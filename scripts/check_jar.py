#!/usr/bin/env python3
"""发布前检查：ModuleManager 注册的模块类是否全部打进了 jar。

用法：python3 scripts/check_jar.py [jar路径]
默认检查 dist/AxtroxxForge-B20.0-forge.1.jar。
"""
import os
import re
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
DEFAULT_JAR = os.path.join(ROOT, "dist", "AxtroxxForge-B20.0-forge.1.jar")
MANAGER = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients",
                       "module", "api", "manager", "ModuleManager.java")
IMPL = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients", "module", "impl")


def main() -> None:
    jar_path = sys.argv[1] if len(sys.argv) > 1 else DEFAULT_JAR
    if not os.path.isfile(jar_path):
        raise SystemExit(f"找不到 jar: {jar_path}")

    src = open(MANAGER, encoding="utf-8").read()
    registered = re.findall(r"this\.register\((\w+)\.class", src)

    packages = {}
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            cls = f[:-5]
            path = os.path.join(dirpath, f)
            first = open(path, encoding="utf-8", errors="ignore").readline().strip()
            packages[cls] = first.replace("package ", "").rstrip(";").strip()

    with zipfile.ZipFile(jar_path) as jar:
        names = set(jar.namelist())
        missing = []
        for cls in registered:
            pkg = packages.get(cls)
            entry = f"{pkg.replace('.', '/')}/{cls}.class" if pkg else ""
            if not entry or entry not in names:
                missing.append(cls)
        impl_count = sum(1 for n in names
                         if n.startswith("com/alan/clients/module/impl/")
                         and n.endswith(".class") and "$" not in n)

    # 别名唯一性：同一别名被两个模块使用会让配置/搜索混乱
    aliases = {}
    dup = []
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            m = re.search(r"@ModuleInfo\(\s*aliases\s*=\s*\{(.*?)\}\s*[,)]", text, re.S)
            if not m:
                continue
            for a in re.findall(r'"([^"]+)"', m.group(1)):
                aliases.setdefault(a.strip(), []).append(f)
    for a, files in aliases.items():
        if len(files) > 1:
            dup.append(f"{a} -> {files}")

    print(f"registered={len(registered)} missing_in_jar={len(missing)} impl_classes_in_jar={impl_count} "
          f"aliases={len(aliases)} duplicate_aliases={len(dup)}")
    if missing:
        print("MISSING: " + ", ".join(missing[:30]))
    for d in dup[:10]:
        print("DUP_ALIAS: " + d)
    if missing or dup:
        raise SystemExit(1)


if __name__ == "__main__":
    main()
