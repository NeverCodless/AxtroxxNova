import java.io.BufferedReader;
import java.io.File;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class ForgeHookConflictReport {
    public static void main(String[] args) throws Exception {
        Map<String, String> methodMap = new HashMap<String, String>();
        for (String file : new String[]{args[2], args[3]}) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(file), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("MD: ")) {
                        String[] p = line.split("\\s+");
                        methodMap.put(p[1] + " " + p[2] + " " + p[3], p[4]);
                    }
                }
            }
        }
        Set<String> hooks = new HashSet<String>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(new java.io.FileInputStream(args[4]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("HOOK\t")) {
                    String[] p = line.split("\\t");
                    hooks.add(p[1] + "\t" + p[2]);
                }
            }
        }
        ZipFile forge = new ZipFile(new File(args[1]));
        int conflicts = 0;
        int missing = 0;
        for (String hook : hooks) {
            String[] parts = hook.split("\\t");
            String className = parts[0];
            String method = parts[1];
            int paren = method.indexOf('(');
            String name = method.substring(0, paren);
            String desc = method.substring(paren);
            String srgName = methodMap.get(className + " " + name + " " + desc);
            if (srgName == null) srgName = name;
            ZipEntry entry = forge.getEntry(className + ".class");
            if (entry == null) { missing++; continue; }
            ClassNode node = new ClassNode(Opcodes.ASM9);
            new ClassReader(forge.getInputStream(entry)).accept(node, 0);
            MethodNode target = null;
            for (MethodNode candidate : node.methods) {
                if (candidate.name.equals(srgName) && candidate.desc.equals(desc)) { target = candidate; break; }
            }
            if (target == null) { missing++; continue; }
            boolean forgeRef = false;
            for (AbstractInsnNode insn : target.instructions.toArray()) {
                if (insn instanceof MethodInsnNode) {
                    String owner = ((MethodInsnNode) insn).owner;
                    if (owner.startsWith("net/minecraftforge") || owner.startsWith("cpw/mods")) forgeRef = true;
                }
            }
            if (forgeRef) {
                conflicts++;
                System.out.println("CONFLICT\t" + className + "\t" + method + "\t" + srgName + desc);
            }
        }
        forge.close();
        System.out.println("hooked_methods=" + hooks.size() + " forge_conflicts=" + conflicts + " missing=" + missing);
    }
}
