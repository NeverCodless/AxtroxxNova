import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class MemberReferenceAudit {
    private static byte[] readAll(InputStream input) throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int count;
        while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        input.close();
        return output.toByteArray();
    }

    private static boolean hasField(Map<String, ClassNode> classes, String owner, String name, String desc, Set<String> seen) {
        if (!seen.add(owner)) return false;
        ClassNode node = classes.get(owner);
        if (node == null) return false;
        for (org.objectweb.asm.tree.FieldNode field : node.fields) {
            if (field.name.equals(name) && field.desc.equals(desc)) return true;
        }
        if (hasField(classes, node.superName, name, desc, seen)) return true;
        for (String iface : node.interfaces) if (hasField(classes, iface, name, desc, seen)) return true;
        return false;
    }

    private static boolean hasMethod(Map<String, ClassNode> classes, String owner, String name, String desc, Set<String> seen) {
        if (!seen.add(owner)) return false;
        ClassNode node = classes.get(owner);
        if (node == null) return false;
        for (MethodNode method : node.methods) {
            if (method.name.equals(name) && method.desc.equals(desc)) return true;
        }
        if (hasMethod(classes, node.superName, name, desc, seen)) return true;
        for (String iface : node.interfaces) if (hasMethod(classes, iface, name, desc, seen)) return true;
        return false;
    }

    public static void main(String[] args) throws Exception {
        Map<String, ClassNode> classes = new HashMap<String, ClassNode>();
        ZipFile forge = new ZipFile(new File(args[1]));
        Enumeration<? extends ZipEntry> entries = forge.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (!entry.getName().endsWith(".class")) continue;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(readAll(forge.getInputStream(entry))).accept(node, 0);
            classes.put(node.name, node);
        }
        forge.close();
        ZipFile mod = new ZipFile(new File(args[0]));
        entries = mod.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (!entry.getName().startsWith("axtroxx/merged-mc/") || !entry.getName().endsWith(".bin")) continue;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(readAll(mod.getInputStream(entry))).accept(node, 0);
            classes.put(node.name, node);
        }
        List<String> missing = new ArrayList<String>();
        Set<String> unique = new HashSet<String>();
        entries = mod.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (!entry.getName().endsWith(".class") || entry.getName().startsWith("net/minecraft/")) continue;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(readAll(mod.getInputStream(entry))).accept(node, 0);
            for (MethodNode method : node.methods) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    if (insn instanceof FieldInsnNode) {
                        FieldInsnNode field = (FieldInsnNode) insn;
                        if (field.owner.startsWith("net/minecraft/")
                                && !hasField(classes, field.owner, field.name, field.desc, new HashSet<String>())) {
                            String key = "FIELD " + field.owner + "." + field.name + " " + field.desc;
                            if (unique.add(key)) missing.add(node.name + "." + method.name + method.desc + " -> " + key);
                        }
                    } else if (insn instanceof MethodInsnNode) {
                        MethodInsnNode call = (MethodInsnNode) insn;
                        if (call.owner.startsWith("net/minecraft/")
                                && !hasMethod(classes, call.owner, call.name, call.desc, new HashSet<String>())) {
                            String key = "METHOD " + call.owner + "." + call.name + call.desc;
                            if (unique.add(key)) missing.add(node.name + "." + method.name + method.desc + " -> " + key);
                        }
                    }
                }
            }
        }
        mod.close();
        System.out.println("missing_members=" + missing.size());
        for (String line : missing) System.out.println(line);
    }
}
