import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.HashSet;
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

public final class HookReportGenerator {
    public static void main(String[] args) throws Exception {
        ZipFile zip = new ZipFile(new File(args[0]));
        PrintWriter out = new PrintWriter(new OutputStreamWriter(new FileOutputStream(args[1]), StandardCharsets.UTF_8));
        Set<String> classes = new HashSet<String>();
        Set<String> methods = new HashSet<String>();
        int hooks = 0;
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (!entry.getName().endsWith(".class") || !entry.getName().startsWith("net/minecraft/")) continue;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            byte[] bytes = zip.getInputStream(entry).readAllBytes();
            if (bytes.length >= 8 && bytes[6] == 0 && bytes[7] > 64) bytes[7] = 64;
            new ClassReader(bytes).accept(node, 0);
            boolean classHit = false;
            for (String iface : node.interfaces) {
                if (iface.startsWith("com/alan/clients")) {
                    out.println("INTERFACE\t" + node.name + "\t" + iface);
                    classHit = true;
                }
            }
            for (org.objectweb.asm.tree.FieldNode field : node.fields) {
                if (field.desc.startsWith("Lcom/alan/clients") || field.desc.startsWith("Lrip/vantage")) {
                    out.println("FIELD\t" + node.name + "\t" + field.name + "\t" + field.desc);
                    classHit = true;
                }
            }
            for (MethodNode method : node.methods) {
                for (AbstractInsnNode insn : method.instructions.toArray()) {
                    String owner = null;
                    String name = null;
                    String desc = null;
                    if (insn instanceof MethodInsnNode) {
                        MethodInsnNode call = (MethodInsnNode) insn;
                        owner = call.owner; name = call.name; desc = call.desc;
                    } else if (insn instanceof FieldInsnNode) {
                        FieldInsnNode field = (FieldInsnNode) insn;
                        owner = field.owner; name = field.name; desc = field.desc;
                    }
                    if (owner == null) continue;
                    if (owner.startsWith("com/alan/clients") || owner.startsWith("rip/vantage")
                            || owner.startsWith("de/florianmichael")) {
                        out.println("HOOK\t" + node.name + "\t" + method.name + method.desc + "\t"
                                + insn.getOpcode() + "\t" + owner + "." + name + desc);
                        hooks++;
                        methods.add(node.name + "." + method.name + method.desc);
                        classHit = true;
                    }
                }
            }
            if (classHit) classes.add(node.name);
        }
        out.close();
        zip.close();
        System.out.println("classes=" + classes.size() + " methods=" + methods.size() + " hooks=" + hooks);
    }
}
