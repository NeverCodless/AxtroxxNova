#!/usr/bin/env python3
"""版本号工具：唯一来源是 gradle.properties 的 version。

版本格式 B<大版本>.<小版本>，产物名 AxtroxxNova-B<大>.<小>.jar：
- 每轮 `bump` 把小版本 +1；
- 小版本 0~9，满 10 归 0 且大版本 +1：B20.9 的下一轮是 B21.0。

用法：
  python3 scripts/version.py             # 打印当前版本
  python3 scripts/version.py jar         # 打印 jar 文件名
  python3 scripts/version.py bump        # 递增小版本并写回 gradle.properties
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PROPS = os.path.join(ROOT, "gradle.properties")
VERSION_LINE = re.compile(r"^version\s*=\s*(\S+)\s*$", re.M)
VERSION_FORMAT = re.compile(r"^B(\d+)\.(\d+)$")
JAR_PREFIX = "AxtroxxNova"


def read_version():
    with open(PROPS, encoding="utf-8") as f:
        m = VERSION_LINE.search(f.read())
    if not m:
        raise SystemExit("gradle.properties 里找不到 version=")
    return m.group(1)


def parse(version):
    m = VERSION_FORMAT.match(version)
    if not m:
        raise SystemExit("无法解析版本号: " + version)
    return int(m.group(1)), int(m.group(2))


def jar_name(version=None):
    version = version or read_version()
    return "%s-%s.jar" % (JAR_PREFIX, version)


def bump():
    version = read_version()
    major, minor = parse(version)
    minor += 1
    if minor > 9:
        major += 1
        minor = 0
    new_version = "B%d.%d" % (major, minor)
    with open(PROPS, encoding="utf-8") as f:
        text = f.read()
    text = VERSION_LINE.sub("version = " + new_version, text)
    with open(PROPS, "w", encoding="utf-8") as f:
        f.write(text)
    print(new_version)
    return new_version


def main():
    args = sys.argv[1:]
    if not args:
        print(read_version())
    elif args[0] == "jar":
        print(jar_name())
    elif args[0] == "bump":
        bump()
    else:
        raise SystemExit(__doc__)


if __name__ == "__main__":
    main()
