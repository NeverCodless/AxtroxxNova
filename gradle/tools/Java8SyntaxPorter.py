#!/usr/bin/env python3
import pathlib
import re
import sys

ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/java")

SIMPLE = re.compile(
    r"^(?P<lead>[ \t]*}\s*)?(?P<indent>[ \t]*)(?P<keyword>if|else\s+if)\s*\(\s*"
    r"(?P<expr>[^()]+?)\s+instanceof\s+"
    r"(?P<type>[A-Za-z_$][\w.$]*(?:\s*<[^()]+?>)?)\s+"
    r"(?P<var>[A-Za-z_$]\w*)\s*\)\s*\{\s*$"
)
NEGATED = re.compile(
    r"^(?P<lead>[ \t]*}\s*)?(?P<indent>[ \t]*)(?P<keyword>if|else\s+if)\s*\(\s*!\s*\(\s*"
    r"(?P<expr>[^()]+?)\s+instanceof\s+"
    r"(?P<type>[A-Za-z_$][\w.$]*(?:\s*<[^()]+?>)?)\s+"
    r"(?P<var>[A-Za-z_$]\w*)\s*\)\s*\)\s*\{\s*$"
)

changed_files = 0
changed_patterns = 0
remaining = []
for path in ROOT.rglob("*.java"):
    text = path.read_text(encoding="utf-8")
    lines = text.splitlines(keepends=True)
    out = []
    file_changed = False
    for line in lines:
        stripped = line.rstrip("\r\n")
        newline = line[len(stripped):]
        m = SIMPLE.match(stripped)
        if m:
            indent = m.group("indent")
            lead = m.group("lead") or ""
            keyword = m.group("keyword")
            expr = m.group("expr").strip()
            typ = m.group("type").strip()
            var = m.group("var")
            cast = f"{indent}    {typ} {var} = ({typ}) ({expr});"
            out.append(f"{lead}{indent}{keyword} ({expr} instanceof {typ}) {{{newline}")
            out.append(f"{cast}{newline}")
            file_changed = True
            changed_patterns += 1
            continue
        m = NEGATED.match(stripped)
        if m:
            indent = m.group("indent")
            lead = m.group("lead") or ""
            keyword = m.group("keyword")
            expr = m.group("expr").strip()
            typ = m.group("type").strip()
            newline = line[len(stripped):]
            out.append(f"{lead}{indent}{keyword} (!({expr} instanceof {typ})) {{{newline}")
            file_changed = True
            changed_patterns += 1
            continue
        if re.search(r"instanceof\s+[A-Za-z_$][\w.$]*(?:\s*<[^()]+?>)?\s+[A-Za-z_$]\w*", stripped):
            remaining.append(f"{path}: {stripped.strip()}")
        out.append(line)
    if file_changed:
        path.write_text("".join(out), encoding="utf-8")
        changed_files += 1

print(f"converted={changed_patterns} files={changed_files} remaining_lines={len(remaining)}")
for line in remaining:
    print(line)
