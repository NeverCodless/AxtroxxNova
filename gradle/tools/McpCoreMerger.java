import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

public final class McpCoreMerger {
    private static final class CompleteRemapper extends Remapper {
        private final Map<String, String> classes = new HashMap<String, String>();
        private final Map<String, String> fields = new HashMap<String, String>();
        private final Map<String, String> methods = new HashMap<String, String>();
        private final Map<String, List<String>> supertypes = new HashMap<String, List<String>>();
        private final Map<String, List<String>> interfacesOf = new HashMap<String, List<String>>();
        /** Global (owner-agnostic) named -> SRG canonical maps, used to collapse duplicate spellings. */
        private final Map<String, String> globalMethodCanon = new HashMap<String, String>();
        private final Map<String, String> globalFieldCanon = new HashMap<String, String>();

        CompleteRemapper(String namedToSrg, String customFields, String customMethods, String classAliases) throws Exception {
            readMapping(namedToSrg, true);
            readMapping(customFields, false);
            readMapping(customMethods, false);
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(classAliases), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("CL: ")) {
                        String[] p = line.split("\\s+");
                        classes.put(p[1], p[2]);
                    }
                }
            }
            loadHierarchy();
        }

        private void loadHierarchy() {
            try (ZipFile zip = new ZipFile("libs/minecraft-deobf.jar")) {
                java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (!entry.getName().endsWith(".class")) continue;
                    byte[] data;
                    try (java.io.InputStream input = zip.getInputStream(entry)) {
                        java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
                        byte[] buffer = new byte[8192];
                        int count;
                        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
                        data = output.toByteArray();
                    }
                    if (data.length >= 8 && data[6] == 0 && data[7] > 64) data[7] = 64;
                    ClassReader reader = new ClassReader(data);
                    List<String> parents = new ArrayList<String>();
                    if (reader.getSuperName() != null) parents.add(reader.getSuperName());
                    List<String> interfaces = new ArrayList<String>();
                    for (String iface : reader.getInterfaces()) {
                        parents.add(iface);
                        interfaces.add(iface);
                    }
                    supertypes.put(reader.getClassName(), parents);
                    interfacesOf.put(reader.getClassName(), interfaces);
                }
            } catch (Exception ignored) {
            }
        }

        private String lookupMethod(String owner, String name, String descriptor) {
            java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<String>();
            Set<String> seen = new HashSet<String>();
            queue.add(owner);
            while (!queue.isEmpty()) {
                String current = queue.removeFirst();
                if (!seen.add(current)) continue;
                String mapped = methods.get(current + " " + name + " " + descriptor);
                if (mapped != null) return mapped;
                List<String> parents = supertypes.get(current);
                if (parents != null) queue.addAll(parents);
            }
            return null;
        }

        private String lookupField(String owner, String name) {
            java.util.ArrayDeque<String> queue = new java.util.ArrayDeque<String>();
            Set<String> seen = new HashSet<String>();
            queue.add(owner);
            while (!queue.isEmpty()) {
                String current = queue.removeFirst();
                if (!seen.add(current)) continue;
                String mapped = fields.get(current + " " + name);
                if (mapped != null) return mapped;
                List<String> parents = supertypes.get(current);
                if (parents != null) queue.addAll(parents);
            }
            return null;
        }

        private void readMapping(String file, boolean namedToSrg) throws Exception {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("FD: ")) {
                        String[] p = line.split("\\s+");
                        String owner;
                        String srg;
                        String named;
                        if (p.length == 4) {
                            owner = p[1]; srg = p[2]; named = p[3];
                        } else if (p.length == 3) {
                            int slash1 = p[1].lastIndexOf('/');
                            int slash2 = p[2].lastIndexOf('/');
                            owner = p[1].substring(0, slash1);
                            srg = p[1].substring(slash1 + 1);
                            named = p[2].substring(slash2 + 1);
                        } else {
                            continue;
                        }
                        String key = owner + " " + (namedToSrg ? named : srg);
                        fields.put(key, namedToSrg ? srg : named);
                        if (namedToSrg) {
                            globalFieldCanon.put(named, srg);
                        }
                    } else if (line.startsWith("MD: ")) {
                        String[] p = line.split("\\s+");
                        String owner;
                        String srg;
                        String desc;
                        String named;
                        if (p.length == 5 && p[1].contains("/") && p[3].contains("/") && p[2].equals(p[4])) {
                            int slash1 = p[1].lastIndexOf('/');
                            int slash3 = p[3].lastIndexOf('/');
                            owner = p[1].substring(0, slash1);
                            srg = p[1].substring(slash1 + 1);
                            desc = p[2];
                            named = p[3].substring(slash3 + 1);
                        } else if (p.length == 5) {
                            owner = p[1]; srg = p[2]; desc = p[3]; named = p[4];
                        } else if (p.length == 4) {
                            int slash1 = p[1].lastIndexOf('/');
                            int slash3 = p[3].lastIndexOf('/');
                            owner = p[1].substring(0, slash1);
                            srg = p[1].substring(slash1 + 1);
                            desc = p[2];
                            named = p[3].substring(slash3 + 1);
                        } else {
                            continue;
                        }
                        String key = owner + " " + (namedToSrg ? named : srg) + " " + desc;
                        methods.put(key, namedToSrg ? srg : named);
                        if (namedToSrg) {
                            globalMethodCanon.put(named + " " + desc, srg);
                        }
                    }
                }
            }
        }

        @Override
        public String map(String internalName) {
            String mapped = classes.get(internalName);
            return mapped == null ? internalName : mapped;
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            String mappedOwner = map(owner);
            String mapped = fields.get(mappedOwner + " " + name);
            if (mapped != null) return mapped;
            mapped = lookupField(mappedOwner, name);
            return mapped == null ? name : mapped;
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            String mappedOwner = map(owner);
            String mappedDesc = mapDesc(descriptor);
            String mapped = methods.get(mappedOwner + " " + name + " " + mappedDesc);
            if (mapped != null) return mapped;
            mapped = lookupMethod(mappedOwner, name, mappedDesc);
            return mapped == null ? name : mapped;
        }

        String canonicalMethod(String name, String desc) {
            String v = globalMethodCanon.get(name + " " + desc);
            return v == null ? name : v;
        }

        String canonicalField(String name) {
            String v = globalFieldCanon.get(name);
            return v == null ? name : v;
        }
    }

    private static final class FrameClassWriter extends ClassWriter {
        private final ClassLoader loader;

        FrameClassWriter(ClassLoader loader) {
            super(ClassWriter.COMPUTE_FRAMES);
            this.loader = loader;
        }

        @Override
        protected String getCommonSuperClass(String type1, String type2) {
            if (type1.startsWith("[") || type2.startsWith("[")) return "java/lang/Object";
            try {
                Class<?> first = Class.forName(type1.replace('/', '.'), false, loader);
                Class<?> second = Class.forName(type2.replace('/', '.'), false, loader);
                if (first.isAssignableFrom(second)) return type1;
                if (second.isAssignableFrom(first)) return type2;
                if (first.isInterface() || second.isInterface()) return "java/lang/Object";
                do {
                    first = first.getSuperclass();
                } while (first != null && !first.isAssignableFrom(second));
                return first == null ? "java/lang/Object" : first.getName().replace('.', '/');
            } catch (Throwable ignored) {
                return "java/lang/Object";
            }
        }
    }

    private static final class Jar {
        private final ZipFile zip;
        Jar(File file) throws Exception { this.zip = new ZipFile(file); }
        ClassNode read(String name) throws Exception {
            ZipEntry entry = zip.getEntry(name + ".class");
            if (entry == null) return null;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            byte[] bytes = readAll(zip.getInputStream(entry));
            if (bytes.length >= 8 && bytes[6] == 0 && bytes[7] > 64) bytes[7] = 64;
            new ClassReader(bytes).accept(node, 0);
            return node;
        }
        private byte[] readAll(java.io.InputStream input) throws Exception {
            java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            input.close();
            return output.toByteArray();
        }
        List<String> classNames() {
            List<String> names = new ArrayList<String>();
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                String name = entries.nextElement().getName();
                if (name.endsWith(".class")) names.add(name.substring(0, name.length() - 6));
            }
            return names;
        }
    }

    public static int downgradeStringConcat(ClassNode node) {
        int rewritten = 0;
        for (MethodNode method : node.methods) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof InvokeDynamicInsnNode)) continue;
                InvokeDynamicInsnNode dynamic = (InvokeDynamicInsnNode) instruction;
                Handle bootstrap = dynamic.bsm;
                if (bootstrap == null || !"java/lang/invoke/StringConcatFactory".equals(bootstrap.getOwner())) continue;
                Type[] arguments = Type.getArgumentTypes(dynamic.desc);
                String recipe;
                int constantIndex;
                if ("makeConcatWithConstants".equals(bootstrap.getName()) && dynamic.bsmArgs.length > 0) {
                    recipe = String.valueOf(dynamic.bsmArgs[0]);
                    constantIndex = 1;
                } else if ("makeConcat".equals(bootstrap.getName())) {
                    char[] placeholders = new char[arguments.length];
                    for (int i = 0; i < placeholders.length; i++) placeholders[i] = '\u0001';
                    recipe = new String(placeholders);
                    constantIndex = 0;
                } else {
                    continue;
                }
                int[] locals = new int[arguments.length];
                int nextLocal = method.maxLocals;
                for (int i = 0; i < arguments.length; i++) {
                    locals[i] = nextLocal;
                    nextLocal += arguments[i].getSize();
                }
                method.maxLocals = Math.max(method.maxLocals, nextLocal);
                for (int i = arguments.length - 1; i >= 0; i--) {
                    method.instructions.insertBefore(dynamic,
                            new VarInsnNode(arguments[i].getOpcode(Opcodes.ISTORE), locals[i]));
                }
                InsnList replacement = new InsnList();
                replacement.add(new TypeInsnNode(Opcodes.NEW, "java/lang/StringBuilder"));
                replacement.add(new InsnNode(Opcodes.DUP));
                replacement.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false));
                int argumentIndex = 0;
                for (int i = 0; i < recipe.length(); i++) {
                    char token = recipe.charAt(i);
                    if (token == '\u0001' && argumentIndex < arguments.length) {
                        Type argument = arguments[argumentIndex++];
                        replacement.add(new VarInsnNode(argument.getOpcode(Opcodes.ILOAD), locals[argumentIndex - 1]));
                        String appendDescriptor;
                        switch (argument.getSort()) {
                            case Type.BOOLEAN:
                                appendDescriptor = "(Z)Ljava/lang/StringBuilder;";
                                break;
                            case Type.CHAR:
                                appendDescriptor = "(C)Ljava/lang/StringBuilder;";
                                break;
                            case Type.BYTE:
                            case Type.SHORT:
                            case Type.INT:
                                appendDescriptor = "(I)Ljava/lang/StringBuilder;";
                                break;
                            case Type.FLOAT:
                                appendDescriptor = "(F)Ljava/lang/StringBuilder;";
                                break;
                            case Type.LONG:
                                appendDescriptor = "(J)Ljava/lang/StringBuilder;";
                                break;
                            case Type.DOUBLE:
                                appendDescriptor = "(D)Ljava/lang/StringBuilder;";
                                break;
                            default:
                                appendDescriptor = "(Ljava/lang/Object;)Ljava/lang/StringBuilder;";
                                break;
                        }
                        replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", appendDescriptor, false));
                    } else if (token == '\u0002' && constantIndex < dynamic.bsmArgs.length) {
                        replacement.add(new LdcInsnNode(String.valueOf(dynamic.bsmArgs[constantIndex++])));
                        replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false));
                    } else {
                        replacement.add(new LdcInsnNode(String.valueOf(token)));
                        replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false));
                    }
                }
                replacement.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "toString", "()Ljava/lang/String;", false));
                method.instructions.insertBefore(dynamic, replacement);
                method.instructions.remove(dynamic);
                rewritten++;
            }
        }
        return rewritten;
    }

    private static boolean hasClientHook(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                String owner = ((MethodInsnNode) insn).owner;
                if (owner.startsWith("com/alan/clients") || owner.startsWith("rip/vantage")
                        || owner.startsWith("de/florianmichael")) return true;
            } else if (insn instanceof FieldInsnNode) {
                String owner = ((FieldInsnNode) insn).owner;
                if (owner.startsWith("com/alan/clients") || owner.startsWith("rip/vantage")
                        || owner.startsWith("de/florianmichael")) return true;
            }
        }
        return false;
    }

    private static ClassNode remap(ClassNode source, Remapper remapper) {
        ClassNode target = new ClassNode(Opcodes.ASM9);
        source.accept(new ClassRemapper(target, remapper));
        return target;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) return method;
        }
        return null;
    }

    private static FieldNode findField(ClassNode node, String name, String desc) {
        for (FieldNode field : node.fields) {
            if (field.name.equals(name) && field.desc.equals(desc)) return field;
        }
        return null;
    }

    /** Final safety pass: remove methods/fields that are the SAME logical member under both a
     *  named and an SRG spelling (e.g. applyEntityAttributes / func_110147_ax). At runtime FML
     *  collapses the two spellings into one and the JVM throws ClassFormatError: Duplicate method.
     *  We canonicalize by the remapper and keep the first (base/Forge) occurrence. */
    private static void dedupeDuplicateMembers(ClassNode node, CompleteRemapper remapper) {
        java.util.Set<String> seenMethods = new java.util.HashSet<String>();
        java.util.Iterator<MethodNode> mi = node.methods.iterator();
        while (mi.hasNext()) {
            MethodNode m = mi.next();
            String canon = remapper.canonicalMethod(m.name, m.desc);
            if (!seenMethods.add(canon + m.desc)) {
                mi.remove();
            }
        }
        java.util.Set<String> seenFields = new java.util.HashSet<String>();
        java.util.Iterator<FieldNode> fi = node.fields.iterator();
        while (fi.hasNext()) {
            FieldNode f = fi.next();
            String canon = remapper.canonicalField(f.name);
            if (!seenFields.add(canon + " " + f.desc)) {
                fi.remove();
            }
        }
    }

    private static void injectCancellableAtHead(MethodNode method, String hookName) {
        InsnList injection = new InsnList();
        injection.add(new VarInsnNode(Opcodes.ALOAD, 0));
        injection.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/alan/clients/core/ForgeHooks", hookName,
                "(Lnet/minecraft/client/Minecraft;)Z", false));
        LabelNode skip = new LabelNode();
        injection.add(new JumpInsnNode(Opcodes.IFEQ, skip));
        injection.add(new InsnNode(Opcodes.RETURN));
        injection.add(skip);
        method.instructions.insert(injection);
    }

    private static void injectBeforeReturns(MethodNode method, String hookName, String descriptor) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.RETURN) continue;
            InsnList injection = new InsnList();
            injection.add(new VarInsnNode(Opcodes.ALOAD, 0));
            injection.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "com/alan/clients/core/ForgeHooks", hookName,
                    descriptor, false));
            method.instructions.insertBefore(insn, injection);
        }
    }

    private static void addObjectFieldInitializer(InsnList injection, String owner, String field, String desc,
                                                   String type, int capacity) {
        injection.add(new VarInsnNode(Opcodes.ALOAD, 0));
        injection.add(new TypeInsnNode(Opcodes.NEW, type));
        injection.add(new InsnNode(Opcodes.DUP));
        if (capacity >= -1 && capacity <= 5) {
            injection.add(new InsnNode(Opcodes.ICONST_0 + capacity));
        } else {
            injection.add(new IntInsnNode(Opcodes.BIPUSH, capacity));
        }
        injection.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, type, "<init>", "(I)V", false));
        injection.add(new FieldInsnNode(Opcodes.PUTFIELD, owner, field, desc));
    }

    private static void addStopWatchInitializer(InsnList injection, String owner, String field) {
        injection.add(new VarInsnNode(Opcodes.ALOAD, 0));
        injection.add(new TypeInsnNode(Opcodes.NEW, "rip/vantage/commons/util/time/StopWatch"));
        injection.add(new InsnNode(Opcodes.DUP));
        injection.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, "rip/vantage/commons/util/time/StopWatch", "<init>", "()V", false));
        injection.add(new FieldInsnNode(Opcodes.PUTFIELD, owner, field, "Lrip/vantage/commons/util/time/StopWatch;"));
    }

    private static void injectConflictHooks(ClassNode base, String className) {
        if (className.equals("net/minecraft/client/Minecraft")) {
            MethodNode start = findMethod(base, "func_71384_a", "()V");
            if (start != null) injectBeforeReturns(start, "onStartGame", "(Lnet/minecraft/client/Minecraft;)V");
            MethodNode tick = findMethod(base, "func_71411_J", "()V");
            if (tick != null) {
                injectCancellableAtHead(tick, "onTick");
            }
            MethodNode rightClick = findMethod(base, "func_147121_ag", "()V");
            if (rightClick != null) injectCancellableAtHead(rightClick, "onRightClick");
            MethodNode keyboard = findMethod(base, "func_71407_l", "()V");
            if (keyboard != null) injectCancellableAtHead(keyboard, "onKeyboard");
        } else if (className.equals("net/minecraft/client/renderer/EntityRenderer")) {
            MethodNode camera = findMethod(base, "func_78474_d", "(F)V");
            if (camera != null) {
                for (AbstractInsnNode insn : camera.instructions.toArray()) {
                    if (!(insn instanceof MethodInsnNode)) continue;
                    MethodInsnNode call = (MethodInsnNode) insn;
                    if (call.owner.equals("net/minecraft/world/biome/BiomeGenBase")
                            && (call.name.equals("getFloatTemperature") || call.name.equals("func_180626_a"))
                            && call.desc.equals("(Lnet/minecraft/util/BlockPos;)F")) {
                        call.setOpcode(Opcodes.INVOKESTATIC);
                        call.owner = "com/alan/clients/core/ForgeHooks";
                        call.name = "getFloatTemperature";
                        call.desc = "(Lnet/minecraft/world/biome/BiomeGenBase;Lnet/minecraft/util/BlockPos;)F";
                        call.itf = false;
                    }
                }
            }
        } else if (className.equals("net/minecraft/entity/Entity")) {
            MethodNode constructor = findMethod(base, "<init>", "(Lnet/minecraft/world/World;)V");
            if (constructor != null) {
                for (AbstractInsnNode insn : constructor.instructions.toArray()) {
                    if (insn.getOpcode() != Opcodes.RETURN) continue;
                    InsnList injection = new InsnList();
                    addObjectFieldInitializer(injection, className, "cqS", "Ljava/util/List;",
                            "com/alan/clients/util/type/EvictingList", 100);
                    addObjectFieldInitializer(injection, className, "cqW", "Lcom/alan/clients/util/type/EvictingList;",
                            "com/alan/clients/util/type/EvictingList", 20);
                    addStopWatchInitializer(injection, className, "crj");
                    addStopWatchInitializer(injection, className, "aie");
                    addStopWatchInitializer(injection, className, "csp");
                    addStopWatchInitializer(injection, className, "bN");
                    constructor.instructions.insertBefore(insn, injection);
                }
            }
        } else if (className.equals("net/minecraft/client/gui/achievement/GuiStats$StatsMobsList")) {
            MethodNode constructor = findMethod(base, "<init>",
                    "(Lnet/minecraft/client/gui/achievement/GuiStats;Lnet/minecraft/client/Minecraft;)V");
            if (constructor != null) {
                AbstractInsnNode[] instructions = constructor.instructions.toArray();
                for (int i = 0; i < instructions.length; i++) {
                    if (!(instructions[i] instanceof FieldInsnNode)) continue;
                    FieldInsnNode field = (FieldInsnNode) instructions[i];
                    if (!field.owner.equals("net/minecraft/client/gui/FontRenderer")
                            || !field.name.equals("field_78288_b")) continue;
                    if (i > 0 && instructions[i - 1] instanceof FieldInsnNode) {
                        FieldInsnNode previous = (FieldInsnNode) instructions[i - 1];
                        if (previous.owner.equals("net/minecraft/client/Minecraft")
                                && previous.name.equals("fontRenderer")) {
                            constructor.instructions.remove(previous);
                        }
                    }
                    constructor.instructions.set(field, new MethodInsnNode(Opcodes.INVOKESTATIC,
                            "com/alan/clients/core/ForgeHooks", "getFontHeight", "()I", false));
                }
            }
        }
    }

    private static URL[] frameClasspath(String[] args) throws Exception {
        List<URL> urls = new ArrayList<URL>();
        urls.add(new File(args[1]).toURI().toURL());
        urls.add(new File("build/stubs/minecraft-deobf-java8.jar").toURI().toURL());
        urls.add(new File("build/stubs/libraries-java8.jar").toURI().toURL());
        urls.add(new File("build/classes/java/main").toURI().toURL());
        for (int i = 9; i < args.length; i++) {
            urls.add(new File(args[i]).toURI().toURL());
        }
        return urls.toArray(new URL[0]);
    }

    public static void main(String[] args) throws Exception {
        Jar patched = new Jar(new File(args[0]));
        Jar forge = new Jar(new File(args[1]));
        URLClassLoader frameLoader = new URLClassLoader(frameClasspath(args), McpCoreMerger.class.getClassLoader());
        CompleteRemapper remapper = new CompleteRemapper(args[2], args[3], args[4], args[5]);
        Set<String> mergeClasses = new HashSet<String>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(args[6]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("HOOK\t") || line.startsWith("FIELD\t") || line.startsWith("INTERFACE\t")) {
                    mergeClasses.add(line.split("\\t")[1]);
                }
            }
        }
        Set<String> conflicts = new HashSet<String>();
        Map<String, String> classAliases = new HashMap<String, String>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(args[5]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("CL: ")) {
                    String[] p = line.split("\\s+");
                    classAliases.put(p[1], p[2]);
                }
            }
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(args[7]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("CONFLICT\t")) {
                    String[] p = line.split("\\t");
                    int paren = p[3].indexOf('(');
                    conflicts.add(p[1] + " " + p[3].substring(0, paren) + " " + p[3].substring(paren));
                }
            }
        }
        Path output = Paths.get(args[8]);
        Files.createDirectories(output);
        int mergedClasses = 0;
        int addedFields = 0;
        int addedMethods = 0;
        int replacedMethods = 0;
        int skippedConflicts = 0;
        List<String> classList = new ArrayList<String>();
        int downgradedStringConcats = 0;
        for (String className : mergeClasses) {
            List<ClassNode> patches = new ArrayList<ClassNode>();
            ClassNode direct = patched.read(className);
            if (direct != null) {
                ClassNode mapped = remap(direct, remapper);
                downgradedStringConcats += downgradeStringConcat(mapped);
                patches.add(mapped);
            }
            for (Map.Entry<String, String> alias : classAliases.entrySet()) {
                if (!alias.getValue().equals(className)) continue;
                ClassNode source = patched.read(alias.getKey());
                if (source != null) {
                    ClassNode mapped = remap(source, remapper);
                    downgradedStringConcats += downgradeStringConcat(mapped);
                    patches.add(mapped);
                }
            }
            if (patches.isEmpty()) continue;
            ClassNode base = forge.read(className);
            int start = 0;
            if (base == null) {
                base = patches.get(0);
                base.version = 52;
                start = 1;
            }
            for (int patchIndex = start; patchIndex < patches.size(); patchIndex++) {
                ClassNode patch = patches.get(patchIndex);
                for (FieldNode field : patch.fields) {
                    if (findField(base, field.name, field.desc) == null) {
                        base.fields.add(field);
                        addedFields++;
                    }
                }
                for (MethodNode method : patch.methods) {
                    MethodNode existing = findMethod(base, method.name, method.desc);
                    if (existing == null) {
                        base.methods.add(method);
                        addedMethods++;
                    } else if (hasClientHook(method)) {
                        String key = className + " " + method.name + " " + method.desc;
                        if (conflicts.contains(key)) {
                            skippedConflicts++;
                            continue;
                        }
                        existing.instructions = method.instructions;
                        existing.tryCatchBlocks = method.tryCatchBlocks;
                        existing.localVariables = method.localVariables;
                        existing.maxStack = method.maxStack;
                        existing.maxLocals = method.maxLocals;
                        replacedMethods++;
                    }
                }
                for (String iface : patch.interfaces) {
                    if (!base.interfaces.contains(iface)) base.interfaces.add(iface);
                }
            }
            injectConflictHooks(base, className);
            dedupeDuplicateMembers(base, remapper);
            base.version = Math.max(base.version, Opcodes.V1_8);
            ClassWriter writer = new FrameClassWriter(frameLoader);
            base.accept(writer);
            Path target = output.resolve(className + ".bin");
            Files.createDirectories(target.getParent());
            Files.write(target, writer.toByteArray());
            classList.add(className);
            mergedClasses++;
        }
        Files.write(output.resolve("merged-classes.txt"), classList, StandardCharsets.UTF_8);
        System.out.println("merged_classes=" + mergedClasses + " added_fields=" + addedFields
                + " added_methods=" + addedMethods + " replaced_methods=" + replacedMethods
                + " skipped_conflicts=" + skippedConflicts + " downgraded_string_concats=" + downgradedStringConcats);
    }
}
