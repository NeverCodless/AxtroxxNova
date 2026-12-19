#!/usr/bin/env python3
"""发布前检查：ModuleManager 注册的模块类是否全部打进了 jar。

用法：python3 scripts/check_jar.py [jar路径]
默认检查 dist/AxtroxxNova-<version>.jar。
"""
import os
import re
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))


def _version():
    with open(os.path.join(ROOT, "gradle.properties"), encoding="utf-8") as f:
        for line in f:
            if line.strip().startswith("version"):
                return line.split("=", 1)[1].strip()
    raise SystemExit("gradle.properties 里找不到 version=")


DEFAULT_JAR = os.path.join(ROOT, "dist", "AxtroxxNova-%s.jar" % _version())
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

    # 配置以 aliases()[0] 作为模块键，首个别名重复会导致配置互相覆盖
    first_alias = {}
    dup_first = []
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            m = re.search(r"@ModuleInfo\(\s*aliases\s*=\s*\{([^}]*)\}", text, re.S)
            if not m:
                continue
            names = re.findall(r'"([^"]+)"', m.group(1))
            if not names:
                continue
            first_alias.setdefault(names[0].strip().lower(), []).append(f)
    for a, files in first_alias.items():
        if len(files) > 1:
            dup_first.append(f"{a} -> {files}")

    # description 引用 i18n 键时必须真实存在，否则 GUI 显示原始 key 或串成别的模块描述
    LANG = os.path.join(ROOT, "src", "main", "resources", "assets", "minecraft",
                        "axtroxx", "text", "en_US.properties")
    lang_keys = set()
    if os.path.isfile(LANG):
        with open(LANG, encoding="utf-8", errors="ignore") as lf:
            for line in lf:
                line = line.strip()
                if line and not line.startswith("#") and "=" in line:
                    lang_keys.add(line.split("=", 1)[0].strip())
    missing_desc = []
    desc_pat = re.compile(r'description\s*=\s*"([^"]+)"')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in desc_pat.finditer(text):
                key = m.group(1)
                if key.startswith("module.") and key not in lang_keys:
                    missing_desc.append(f"{f}: {key}")

    # 其它语言包缺 en_US 的键时，玩家会看到原始 i18n key；zh_ZH 为中文默认，必须齐全
    missing_locale = []
    text_dir = os.path.join(ROOT, "src", "main", "resources", "assets", "minecraft", "axtroxx", "text")
    if os.path.isdir(text_dir):
        def _load_keys(path):
            keys = {}
            with open(path, encoding="utf-8", errors="ignore") as lf:
                for line in lf:
                    line = line.strip()
                    if line and not line.startswith("#") and "=" in line:
                        keys[line.split("=", 1)[0].strip()] = True
            return keys
        en_path = os.path.join(text_dir, "en_US.properties")
        if os.path.isfile(en_path):
            en_keys = _load_keys(en_path)
            for f in os.listdir(text_dir):
                if not f.endswith(".properties") or f == "en_US.properties":
                    continue
                loc_keys = _load_keys(os.path.join(text_dir, f))
                miss = [k for k in en_keys if k not in loc_keys]
                # 所有语言包都必须覆盖 en_US（缺键会显示原始 i18n key）
                if miss:
                    missing_locale.append(f"{f}: {len(miss)} keys, e.g. {miss[:3]}")

    # Category 枚举引用的 i18n 键必须在语言包里存在
    missing_category = []
    cat_enum = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients", "module", "api", "Category.java")
    if os.path.isfile(cat_enum) and os.path.isfile(LANG):
        cat_text = open(cat_enum, encoding="utf-8", errors="ignore").read()
        for m in re.finditer(r'Category\(\s*"([^"]+)"', cat_text):
            if m.group(1) not in lang_keys:
                missing_category.append(m.group(1))

    # 死设置：声明后从未被读取（.wo()/.wA()/wv() 或 this.x），排除 ModeValue 容器与带 supplier 的
    dead_settings = []
    decl_pat = re.compile(r'private\s+final\s+(BooleanValue|NumberValue|BoundsNumberValue|ColorValue|StringValue|KeybindValue|DragValue)\s+(\w+)\s*=')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in decl_pat.finditer(text):
                name = m.group(2)
                if re.search(r'\b' + re.escape(name) + r'\s*\.\s*(wo|wA|wv)\s*\(', text):
                    continue
                if len(re.findall(r'\b' + re.escape(name) + r'\b', text)) > 1:
                    continue
                # 声明行带 supplier/子模式构造（new XxxMode(...)）或 () -> 的是容器，不是死设置
                line = text[m.start():text.find(';', m.start()) + 1]
                if 'new ' in line or '() ->' in line or '->' in line:
                    continue
                dead_settings.append(f"{f}: {name}")

    # category 必须是 Category 枚举里真实存在的值
    bad_category = []
    cat_src = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients", "module", "api", "Category.java")
    if os.path.isfile(cat_src):
        valid_cats = set(re.findall(r'^\s{4}([A-Z_]+)\s*\(', open(cat_src, encoding="utf-8", errors="ignore").read(), re.M))
        cat_use = re.compile(r'category\s*=\s*Category\.(\w+)')
        for dirpath, _, filenames in os.walk(IMPL):
            for f in filenames:
                if not f.endswith(".java"):
                    continue
                text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
                if "@ModuleInfo" not in text:
                    continue
                m = cat_use.search(text)
                if not m:
                    bad_category.append(f"{f}: no category")
                elif m.group(1) not in valid_cats:
                    bad_category.append(f"{f}: Category.{m.group(1)} not in enum")

    # 已注册模块的 Render2D 若绘制文字/矩形却未检查 hideGUI，按 F1 仍会显示
    hud_no_hidegui = []
    # Mode<T> 子类的 Render2D 监听器由父模块统一管理，单独审计（见 targetinfo/nametags 目录），门禁只覆盖 Module 本身
    MODE_SUBCLASSES = set()
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            if re.search(r'class\s+\w+[^{]*extends\s+Mode<', text):
                MODE_SUBCLASSES.add(f[:-5])
    draw_pat = re.compile(r'(RenderUtil\.|fontRendererObj|FontManager\.|\.getStringWidth\()')
    listener_re = re.compile(r'Listener<\s*Render2DEvent\s*>\s+\w+\s*=\s*\w+\s*->\s*\{')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            cls = f[:-5]
            if cls not in registered:
                continue
            if cls in ("Debugger", "Spotify", "LegitReach"):
                continue  # 调试/战斗提示类，按设计不受 F1 影响
            if cls in MODE_SUBCLASSES:
                continue  # Mode 由父模块生命周期管理；父模块 Render2D 已判 hideGUI，模式自己的监听器另行单独审计
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in listener_re.finditer(text):
                pos = m.end() - 1
                depth = 0
                j = pos
                while j < len(text):
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    j += 1
                body = text[pos:j]
                if "hideGUI" in body:
                    continue
                if draw_pat.search(body):
                    hud_no_hidegui.append(cls)

    # 注册类必须带 @ModuleInfo，否则 UI/序列化会出错
    missing_info = []
    for cls in registered:
        path = None
        for dirpath, _, filenames in os.walk(IMPL):
            if cls + ".java" in filenames:
                path = os.path.join(dirpath, cls + ".java")
                break
        if path is None:
            missing_info.append(cls)
            continue
        if "@ModuleInfo" not in open(path, encoding="utf-8", errors="ignore").read():
            missing_info.append(cls)

    # 设置项静态校验：NumberValue 边界、ModeValue 默认值
    num_bad = []
    mode_bad = []
    bounds_pat = re.compile(r'new BoundsNumberValue\(\s*"([^"]+)"\s*,\s*this\s*,\s*-?[\d.]+F?\s*,\s*-?[\d.]+F?\s*,\s*(-?[\d.]+)F?\s*,\s*(-?[\d.]+)F?')
    mode_pat = re.compile(r'new ModeValue\([^;]*?\)\s*((?:\.add\(new SubMode\("[^"]+"\)\)\s*)+)\.setDefault\("([^"]+)"\)', re.S)
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in bounds_pat.finditer(text):
                name, lo, hi = m.group(1), float(m.group(2)), float(m.group(3))
                if lo > hi:
                    num_bad.append(f"{f}: {name} min>max ({lo}>{hi})")
            for m in mode_pat.finditer(text):
                subs = set(re.findall(r'new SubMode\("([^"]+)"\)', m.group(1)))
                if m.group(2) not in subs:
                    mode_bad.append(f"{f}: default {m.group(2)} not in {sorted(subs)}")

    # 包线程监听器里直接写 thePlayer 字段是跨线程数据竞争（必须包 MainThreadUtil.run）
    netty_writes = []
    listener_pat = re.compile(r"Listener<\s*(?:PacketReceiveEvent|PacketSendEvent)\s*>\s+\w+\s*=\s*\w+\s*->\s*\{")
    write_pat = re.compile(r"aEg\.thePlayer\.\w+\s*=(?!=)")
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in listener_pat.finditer(text):
                pos = m.end() - 1
                depth = 0
                j = pos
                while j < len(text):
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    j += 1
                body = text[pos:j]
                if "MainThreadUtil.run" in body:
                    continue
                if write_pat.search(body):
                    netty_writes.append(f)

    # 设置项重名：同模块内两个 Value 同名会让配置互相覆盖
    dup_setting = []
    setting_pat = re.compile(r'new\s+(?:BooleanValue|NumberValue|BoundsNumberValue|ModeValue|ColorValue|StringValue|DragValue|KeybindValue)\(\s*"([^"]+)"')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            seen = {}
            for m in setting_pat.finditer(text):
                seen[m.group(1)] = seen.get(m.group(1), 0) + 1
            for name, n in seen.items():
                if n > 1:
                    dup_setting.append(f"{f}: {name} x{n}")

    # NumberValue 步长 <=0（GUI 无法拖动）或 min>max
    bad_step = []
    nv_pat = re.compile(r'new NumberValue\(\s*"([^"]+)"\s*,\s*this\s*,\s*(-?[\d.]+)[dDfF]?\s*,\s*(-?[\d.]+)[dDfF]?\s*,\s*(-?[\d.]+)[dDfF]?\s*,\s*(-?[\d.]+)[dDfF]?')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in nv_pat.finditer(text):
                lo, hi, step = float(m.group(3)), float(m.group(4)), float(m.group(5))
                if step <= 0 or lo > hi:
                    bad_step.append(f"{f}: {m.group(1)} min={lo} max={hi} step={step}")

    # 门禁 11：Mode 必须覆写 toString（配置保存依赖它，缺了会写对象地址导致模式丢失）
    mode_no_tostring = []
    mode_path = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients", "value", "Mode.java")
    if os.path.isfile(mode_path):
        mode_text = open(mode_path, encoding="utf-8", errors="ignore").read()
        if "public String toString()" not in mode_text:
            mode_no_tostring.append("Mode.java")
    else:
        mode_no_tostring.append("Mode.java missing")

    # 门禁 12：onEnable 里解引用 thePlayer 必须有前置空判（主菜单启用否则静默回滚）
    enable_deref = []
    enable_pat = re.compile(r'public\s+void\s+onEnable\s*\(\)\s*\{')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            for m in enable_pat.finditer(text):
                pos = m.end() - 1
                depth = 0
                j = pos
                while j < len(text):
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    j += 1
                body = text[pos:j]
                if "aEg.thePlayer." in body and "thePlayer == null" not in body and "thePlayer != null" not in body:
                    enable_deref.append(f)

    # 门禁 13：PacketReceive(Netty 线程) 里写的 static 字段必须 volatile，否则主线程可能读不到
    static_vis = []
    static_decl = re.compile(r'\bstatic\s+(?!final)(?!volatile)(boolean|int|long|float|double)\s+(\w+)\s*[;=]')
    recv_listener = re.compile(r'Listener<[^>]*Packet(?:Receive|Send)Event[^>]*>\s+\w+\s*=')
    COMPONENTS = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients", "component", "impl")
    for scan_root in (IMPL, COMPONENTS):
        for dirpath, _, filenames in os.walk(scan_root):
          for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            if "PacketReceiveEvent" not in text and "PacketSendEvent" not in text:
                continue
            names = [m.group(2) for m in static_decl.finditer(text)]
            if not names:
                continue
            for m in recv_listener.finditer(text):
                pos = m.end() - 1
                depth = 0
                j = pos
                while j < len(text):
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    j += 1
                body = text[pos:j]
                for name in names:
                    if re.search(r'\b' + re.escape(name) + r'\s*=(?!=)', body):
                        static_vis.append(f"{f}: {name}")

    # 门禁 14：description 键必须归属本模块（类名与键里的模块段互含），防止借用别人的描述
    desc_mismatch = []
    ALLOWED_LEGACY_DESC = {
        "bwutils", "antifsuffocate", "projectionesp", "eagle", "aimbacktract"
    }
    desc_key_pat = re.compile(r'description\s*=\s*"(module\.([a-z0-9_]+)\.([a-z0-9_]+)\.description)"')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            m = re.search(r'@ModuleInfo\(([^)]*)\)', text, re.S)
            if not m:
                continue
            dm = desc_key_pat.search(m.group(1))
            if not dm:
                continue
            modseg = dm.group(3)
            if modseg in ALLOWED_LEGACY_DESC:
                continue
            cls = f[:-5].lower()
            if modseg not in cls and cls not in modseg:
                desc_mismatch.append(f"{f}: {dm.group(1)}")

    # 门禁 15：渲染监听器里的 GL 矩阵/属性栈必须配平（push 数 == pop 数），否则 UI 整体错位
    gl_unbalanced = []
    gl_listener = re.compile(r'Listener<(?:Render2DEvent|Render3DEvent)>')
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            if "Render2DEvent" not in text and "Render3DEvent" not in text:
                continue
            for m in gl_listener.finditer(text):
                pos = text.find("{", m.end())
                if pos < 0:
                    continue
                depth = 0
                j = pos
                while j < len(text):
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    j += 1
                body = text[pos:j + 1]
                pushes = body.count("pushMatrix()") + body.count("pushAttrib()")
                pops = body.count("popMatrix()") + body.count("popAttrib()")
                if pushes != pops:
                    gl_unbalanced.append(f"{f}: push={pushes} pop={pops}")

    # 门禁 16：渲染监听器里 disable 的 GL 状态必须有对应 enable 或 pushAttrib 保护，否则污染原版渲染
    gl_state_leak = []
    for dirpath, _, filenames in os.walk(IMPL):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            if "Render2DEvent" not in text and "Render3DEvent" not in text:
                continue
            for m in gl_listener.finditer(text):
                pos = text.find("{", m.end())
                if pos < 0:
                    continue
                depth = 0
                j = pos
                while j < len(text):
                    if text[j] == "{":
                        depth += 1
                    elif text[j] == "}":
                        depth -= 1
                        if depth == 0:
                            break
                    j += 1
                body = text[pos:j + 1]
                if "pushAttrib" in body:
                    continue
                dis = set(re.findall(r'GlStateManager\.(disable\w+)\(\)', body))
                en = set(re.findall(r'GlStateManager\.(enable\w+)\(\)', body))
                missing = [x for x in dis if "enable" + x[len("disable"):] not in en]
                if missing:
                    gl_state_leak.append(f"{f}: {missing}")

    # 门禁 17：任何 new Thread( 都必须设守护线程。MC 1.8.9 退出不走 System.exit，
    # 一个非守护线程卡在 HTTP/DNS 上，关游戏后 java 进程就退不出去。
    non_daemon = []
    JAVA_SRC = os.path.join(ROOT, "src", "main", "java")
    for dirpath, _, filenames in os.walk(JAVA_SRC):
        for f in filenames:
            if not f.endswith(".java"):
                continue
            text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
            sites = [m.start() for m in re.finditer(r"new\s+Thread\s*\(", text)]
            if not sites:
                continue
            if text.count("setDaemon") >= len(sites):
                continue  # 每个线程都有 setDaemon，整文件跳过
            for pos in sites:
                window = text[pos:pos + 2000]
                if "setDaemon" in window or "ThreadUtil.daemonThread" in window:
                    continue
                line = text.count("\n", 0, pos) + 1
                non_daemon.append(f"{f}:{line}")

    # 门禁 18：component/impl 下的非抽象组件必须在 ComponentManager 注册，否则监听器永不派发（死组件）
    unregistered_components = []
    CM = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients",
                      "component", "ComponentManager.java")
    COMP_IMPL = os.path.join(ROOT, "src", "main", "java", "com", "alan", "clients",
                             "component", "impl")
    if os.path.isfile(CM) and os.path.isdir(COMP_IMPL):
        cm_text = open(CM, encoding="utf-8", errors="ignore").read()
        cm_registered = set(re.findall(r"new\s+(\w+)\s*\(\s*\)", cm_text))
        # 收集全项目源码文本，用于判断未注册类是否被其它地方 new/引用
        all_src = {}
        for dirpath, _, filenames in os.walk(JAVA_SRC):
            for f in filenames:
                if not f.endswith(".java"):
                    continue
                all_src[f] = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
        for dirpath, _, filenames in os.walk(COMP_IMPL):
            for f in filenames:
                if not f.endswith(".java"):
                    continue
                cls = f[:-5]
                if cls in cm_registered:
                    continue
                text = all_src.get(f, "")
                # 只审计真正的 Component 子类；工具/渲染类（implements X）不算
                if not re.search(r"class\s+" + re.escape(cls) + r"\s+extends\s+\w*Component\b", text):
                    continue
                if re.search(r"\babstract\s+class\s+" + re.escape(cls) + r"\b", text):
                    continue
                refs = 0
                for other, otext in all_src.items():
                    if other == f:
                        continue
                    if re.search(r"\b" + re.escape(cls) + r"\b", otext):
                        refs += 1
                if refs == 0:
                    unregistered_components.append(f)

    # 门禁 19：PacketReceive/Send 监听器在 Netty 线程派发，直接 add/put/clear 非并发集合字段会并发损坏
    netty_plain_collections = []
    plain_field = re.compile(r'(?:private|protected|public)\s+(?:static\s+)?(?:final\s+)?(ArrayList|HashMap|HashSet|LinkedList|List|Map|Set)<[^>]*>\s+(\w+)\s*=')
    packet_listener = re.compile(r'Listener<\s*Packet(?:Receive|Send)Event\s*>\s+\w+\s*=\s*\w+\s*->\s*\{')
    for scan_root in (IMPL, COMPONENTS):
        for dirpath, _, filenames in os.walk(scan_root):
            for f in filenames:
                if not f.endswith(".java"):
                    continue
                text = open(os.path.join(dirpath, f), encoding="utf-8", errors="ignore").read()
                if "PacketReceiveEvent" not in text and "PacketSendEvent" not in text:
                    continue
                names = []
                for fm in plain_field.finditer(text):
                    decl_end = text.find(";", fm.start())
                    decl = text[fm.start():decl_end + 1 if decl_end >= 0 else len(text)]
                    if "Concurrent" in decl or "synchronized" in decl:
                        continue
                    names.append(fm.group(2))
                if not names:
                    continue
                for lm in packet_listener.finditer(text):
                    pos = text.find("{", lm.end() - 1)
                    if pos < 0:
                        continue
                    depth = 0
                    j = pos
                    while j < len(text):
                        if text[j] == "{":
                            depth += 1
                        elif text[j] == "}":
                            depth -= 1
                            if depth == 0:
                                break
                        j += 1
                    body = text[pos:j]
                    if "MainThreadUtil.run" in body:
                        continue
                    for name in names:
                        if re.search(r'(?:this\.)?' + re.escape(name) + r'\.(?:add|put|remove|clear|removeIf)\s*\(', body):
                            netty_plain_collections.append(f"{f}: {name}")

    print(f"registered={len(registered)} missing_in_jar={len(missing)} impl_classes_in_jar={impl_count} "
          f"aliases={len(aliases)} duplicate_aliases={len(dup)} bad_bounds={len(num_bad)} bad_mode_default={len(mode_bad)} "
          f"missing_module_info={len(missing_info)} netty_player_writes={len(netty_writes)} "
          f"dup_setting={len(dup_setting)} bad_step={len(bad_step)} dup_first_alias={len(dup_first)} "
          f"missing_desc_key={len(missing_desc)} locale_gaps={len(missing_locale)} dead_settings={len(dead_settings)} bad_category={len(bad_category)} hud_no_hidegui={len(hud_no_hidegui)} "
          f"missing_category={len(missing_category)} mode_no_tostring={len(mode_no_tostring)} "
          f"enable_player_deref={len(enable_deref)} static_visibility={len(static_vis)} "
          f"desc_mismatch={len(desc_mismatch)} gl_unbalanced={len(gl_unbalanced)} "
          f"gl_state_leak={len(gl_state_leak)} non_daemon_threads={len(non_daemon)} "
          f"unregistered_components={len(unregistered_components)} "
          f"netty_plain_collections={len(netty_plain_collections)}")
    if missing:
        print("MISSING: " + ", ".join(missing[:30]))
    for d in dup[:10]:
        print("DUP_ALIAS: " + d)
    for b in num_bad[:10]:
        print("BAD_BOUNDS: " + b)
    for b in mode_bad[:10]:
        print("BAD_MODE_DEFAULT: " + b)
    for b in missing_info[:10]:
        print("MISSING_MODULE_INFO: " + b)
    for w in netty_writes[:10]:
        print("NETTY_PLAYER_WRITE: " + w)
    for d in dup_setting[:10]:
        print("DUP_SETTING: " + d)
    for b in bad_step[:10]:
        print("BAD_STEP: " + b)
    for d in dup_first[:10]:
        print("DUP_FIRST_ALIAS: " + d)
    for d in missing_desc[:10]:
        print("MISSING_DESC_KEY: " + d)
    for d in missing_locale[:10]:
        print("LOCALE_GAP: " + d)
    for d in missing_category[:10]:
        print("MISSING_CATEGORY_KEY: " + d)
    for d in dead_settings[:10]:
        print("DEAD_SETTING: " + d)
    for d in bad_category[:10]:
        print("BAD_CATEGORY: " + d)
    for d in hud_no_hidegui[:15]:
        print("HUD_NO_HIDEGUI: " + d)
    for d in non_daemon[:10]:
        print("NON_DAEMON_THREAD: " + d)
    for d in unregistered_components[:10]:
        print("UNREGISTERED_COMPONENT: " + d)
    for d in netty_plain_collections[:10]:
        print("NETTY_PLAIN_COLLECTION: " + d)
    # 门禁 11-17 之前只打印不参与退出码，等于没设门禁；这里全部纳入
    if (missing or dup or num_bad or mode_bad or missing_info or netty_writes or dup_setting
            or bad_step or dup_first or missing_desc or missing_locale or missing_category
            or dead_settings or bad_category or hud_no_hidegui or mode_no_tostring
            or enable_deref or static_vis or desc_mismatch or gl_unbalanced or gl_state_leak
            or non_daemon or unregistered_components or netty_plain_collections):
        raise SystemExit(1)


if __name__ == "__main__":
    main()
