#!/usr/bin/env python3
import pathlib
import re
import sys

ROOT = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "src/main/java")
RECORD = re.compile(r"(?m)^(?P<indent>[ \t]*)(?P<visibility>(?:(?:public|protected|private)\s+)?)record\s+(?P<name>[A-Za-z_$]\w*)\s*\((?P<components>[^)]*)\)\s*\{")


def split_components(text):
    if not text.strip():
        return []
    parts = []
    start = 0
    depth = 0
    for i, char in enumerate(text):
        if char == '<':
            depth += 1
        elif char == '>':
            depth -= 1
        elif char == ',' and depth == 0:
            parts.append(text[start:i].strip())
            start = i + 1
    parts.append(text[start:].strip())
    result = []
    for part in parts:
        m = re.match(r"(.+?)\s+([A-Za-z_$]\w*)$", part)
        if not m:
            raise ValueError(f"cannot parse record component: {part}")
        result.append((m.group(1).strip(), m.group(2)))
    return result


def find_matching_brace(text, start):
    depth = 0
    i = start
    quote = None
    while i < len(text):
        char = text[i]
        if quote:
            if char == '\\':
                i += 2
                continue
            if char == quote:
                quote = None
        elif char in ('"', "'"):
            quote = char
        elif char == '{':
            depth += 1
        elif char == '}':
            depth -= 1
            if depth == 0:
                return i
        i += 1
    raise ValueError("unmatched brace")


def primitive(typ):
    return typ in {"byte", "short", "int", "long", "char", "boolean", "float", "double"}


converted = 0
for path in ROOT.rglob("*.java"):
    text = path.read_text(encoding="utf-8")
    edits = []
    for match in RECORD.finditer(text):
        indent = match.group("indent")
        visibility = match.group("visibility")
        name = match.group("name")
        components = split_components(match.group("components"))
        body_start = text.find('{', match.start())
        body_end = find_matching_brace(text, body_start)
        body = text[body_start + 1:body_end].strip("\n")
        static = "static " if indent else ""
        lines = [f"{indent}{visibility}{static}final class {name} {{"]
        for typ, field in components:
            lines.append(f"{indent}    private final {typ} {field};")
        lines.append("")
        params = ", ".join(f"{typ} {field}" for typ, field in components)
        lines.append(f"{indent}    {visibility}{name}({params}) {{")
        for _, field in components:
            lines.append(f"{indent}        this.{field} = {field};")
        lines.append(f"{indent}    }}")
        for typ, field in components:
            lines.append("")
            lines.append(f"{indent}    public {typ} {field}() {{")
            lines.append(f"{indent}        return this.{field};")
            lines.append(f"{indent}    }}")
        if body:
            lines.append("")
            lines.append(body)
        lines.append("")
        lines.append(f"{indent}    @Override")
        lines.append(f"{indent}    public boolean equals(Object other) {{")
        lines.append(f"{indent}        if (this == other) return true;")
        lines.append(f"{indent}        if (!(other instanceof {name})) return false;")
        lines.append(f"{indent}        {name} that = ({name}) other;")
        if components:
            checks = []
            for typ, field in components:
                checks.append(f"this.{field} == that.{field}" if primitive(typ) else f"java.util.Objects.equals(this.{field}, that.{field})")
            lines.append(f"{indent}        return " + " && ".join(checks) + ";")
        else:
            lines.append(f"{indent}        return true;")
        lines.append(f"{indent}    }}")
        lines.append("")
        lines.append(f"{indent}    @Override")
        lines.append(f"{indent}    public int hashCode() {{")
        fields = ", ".join(field for _, field in components)
        lines.append(f"{indent}        return java.util.Objects.hash({fields});")
        lines.append(f"{indent}    }}")
        lines.append("")
        lines.append(f"{indent}    @Override")
        lines.append(f"{indent}    public String toString() {{")
        fields_text = ' + ", " + '.join(f'"{field}=" + this.{field}' for _, field in components)
        lines.append(f'{indent}        return "{name}[" + {fields_text} + "]";')
        lines.append(f"{indent}    }}")
        lines.append(f"{indent}}}")
        edits.append((match.start(), body_end + 1, "\n".join(lines)))
        converted += 1
    for start, end, replacement in reversed(edits):
        text = text[:start] + replacement + text[end:]
    if edits:
        path.write_text(text, encoding="utf-8")
print(f"converted_records={converted}")
