import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

public final class ClassAliasGenerator {
    private static final class Info {
        String name;
        String superName;
        List<String> interfaces = new ArrayList<String>();
        List<String> methods = new ArrayList<String>();
        List<String> descriptors = new ArrayList<String>();
        List<String> fields = new ArrayList<String>();
        Set<String> methodSet = new HashSet<String>();
    }

    private static Info read(ZipFile zip, String name) throws Exception {
        ZipEntry entry = zip.getEntry(name + ".class");
        if (entry == null) return null;
        ClassNode node = new ClassNode(Opcodes.ASM9);
        byte[] bytes = zip.getInputStream(entry).readAllBytes();
        if (bytes.length >= 8 && bytes[6] == 0 && bytes[7] > 64) bytes[7] = 64;
        new ClassReader(bytes).accept(node, 0);
        Info info = new Info();
        info.name = node.name;
        info.superName = node.superName;
        info.interfaces.addAll(node.interfaces);
        for (MethodNode method : node.methods) {
            info.methods.add(method.name + method.desc);
            info.descriptors.add(method.desc);
            info.methodSet.add(method.name + method.desc);
        }
        for (FieldNode field : node.fields) info.fields.add(field.desc);
        Collections.sort(info.methods);
        Collections.sort(info.descriptors);
        Collections.sort(info.fields);
        return info;
    }

    private static int score(Info alias, Info candidate) {
        int score = 0;
        for (String method : alias.methods) if (candidate.methodSet.contains(method)) score += 10;
        for (String desc : alias.descriptors) if (candidate.descriptors.contains(desc)) score += 2;
        if (alias.fields.equals(candidate.fields)) score += 8;
        if (alias.superName != null && alias.superName.equals(candidate.superName)) score += 4;
        for (String iface : alias.interfaces) if (candidate.interfaces.contains(iface)) score += 3;
        return score;
    }

    public static void main(String[] args) throws Exception {
        ZipFile patched = new ZipFile(new File(args[0]));
        ZipFile mapped = new ZipFile(new File(args[1]));
        Map<String, Info> mappedInfos = new HashMap<String, Info>();
        java.util.Enumeration<? extends ZipEntry> entries = mapped.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (!name.endsWith(".class")) continue;
            String className = name.substring(0, name.length() - 6);
            Info info = read(mapped, className);
            if (info != null) mappedInfos.put(className, info);
        }
        List<String> lines = new ArrayList<String>();
        int matched = 0;
        int unmatched = 0;
        entries = patched.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (!name.endsWith(".class") || !name.startsWith("net/minecraft/")) continue;
            String className = name.substring(0, name.length() - 6);
            if (mappedInfos.containsKey(className)) continue;
            String simple = className.substring(className.lastIndexOf('/') + 1);
            if (!simple.matches("[a-z][A-Za-z0-9]*")) continue;
            Info alias = read(patched, className);
            if (alias == null) continue;
            String best = null;
            int bestScore = 0;
            int secondScore = 0;
            for (Info candidate : mappedInfos.values()) {
                int value = score(alias, candidate);
                if (value > bestScore) {
                    secondScore = bestScore;
                    bestScore = value;
                    best = candidate.name;
                } else if (value > secondScore) {
                    secondScore = value;
                }
            }
            int max = Math.max(1, alias.methods.size() * 6);
            if (best != null && bestScore >= max && bestScore > secondScore) {
                lines.add("CL: " + className + " " + best);
                matched++;
            } else {
                unmatched++;
                System.out.println("UNMATCHED " + className + " best=" + best + " score=" + bestScore + " second=" + secondScore);
            }
        }
        Files.write(Path.of(args[2]), lines, StandardCharsets.UTF_8);
        patched.close();
        mapped.close();
        System.out.println("matched=" + matched + " unmatched=" + unmatched);
    }
}
