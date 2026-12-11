import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.ArrayDeque;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

public final class OptifineInterfaceRemapper {
    private static Map<String, List<String>> loadHierarchy() {
        Map<String, List<String>> parents = new HashMap<String, List<String>>();
        try (ZipFile zip = new ZipFile("libs/minecraft-deobf.jar")) {
            java.util.Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                if (!entry.getName().endsWith(".class")) continue;
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                try (java.io.InputStream input = zip.getInputStream(entry)) {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
                }
                byte[] data = bytes.toByteArray();
                if (data.length >= 8 && data[6] == 0 && data[7] > 64) data[7] = 64;
                ClassReader reader = new ClassReader(data);
                List<String> list = new ArrayList<String>();
                for (String iface : reader.getInterfaces()) list.add(iface);
                parents.put(reader.getClassName(), list);
            }
        } catch (Exception ignored) {
        }
        return parents;
    }

    private static Set<String> allInterfaces(ClassNode node, Map<String, List<String>> hierarchy) {
        Set<String> result = new HashSet<String>();
        ArrayDeque<String> queue = new ArrayDeque<String>();
        for (String iface : node.interfaces) queue.add(iface);
        while (!queue.isEmpty()) {
            String current = queue.removeFirst();
            if (!result.add(current)) continue;
            List<String> parents = hierarchy.get(current);
            if (parents != null) queue.addAll(parents);
        }
        return result;
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> interfaceMethods = new HashMap<String, String>();
        Map<String, List<String>> hierarchy = loadHierarchy();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(args[2]), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.startsWith("MD: ")) continue;
                String[] parts = line.split("\\s+");
                if (parts.length < 5) continue;
                interfaceMethods.put(parts[1] + " " + parts[2] + " " + parts[3], parts[4]);
            }
        }
        int remapped = 0;
        try (ZipInputStream zin = new ZipInputStream(new FileInputStream(args[0]));
             ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(args[1]))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zin.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
                int count;
                while ((count = zin.read(buffer)) != -1) bytes.write(buffer, 0, count);
                byte[] data = bytes.toByteArray();
                if (entry.getName().endsWith(".class")) {
                    ClassReader reader = new ClassReader(data);
                    ClassNode node = new ClassNode(Opcodes.ASM9);
                    reader.accept(node, 0);
                    Set<String> implemented = allInterfaces(node, hierarchy);
                    for (MethodNode method : node.methods) {
                        for (String iface : implemented) {
                            String target = interfaceMethods.get(iface + " " + method.name + " " + method.desc);
                            if (target == null || target.equals(method.name)) continue;
                            String oldName = method.name;
                            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                                if (instruction instanceof MethodInsnNode) {
                                    MethodInsnNode call = (MethodInsnNode) instruction;
                                    if (call.owner.equals(node.name) && call.name.equals(oldName)
                                            && call.desc.equals(method.desc)) {
                                        call.name = target;
                                    }
                                }
                            }
                            method.name = target;
                            remapped++;
                            break;
                        }
                    }
                    ClassWriter writer = new ClassWriter(0);
                    node.accept(writer);
                    data = writer.toByteArray();
                }
                zout.putNextEntry(new ZipEntry(entry.getName()));
                zout.write(data);
                zout.closeEntry();
            }
        }
        System.out.println("OptiFine interface remap complete: " + remapped);
    }
}
