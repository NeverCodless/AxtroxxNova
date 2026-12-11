import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

public final class MethodMappingGenerator {
    private static final class Jar {
        private final ZipFile zip;
        Jar(File file) throws IOException { this.zip = new ZipFile(file); }
        ClassNode read(String name) throws IOException {
            ZipEntry entry = zip.getEntry(name + ".class");
            if (entry == null) return null;
            ClassNode node = new ClassNode(Opcodes.ASM9);
            java.io.ByteArrayOutputStream buffer = new java.io.ByteArrayOutputStream();
            byte[] chunk = new byte[8192];
            int count;
            java.io.InputStream input = zip.getInputStream(entry);
            while ((count = input.read(chunk)) != -1) buffer.write(chunk, 0, count);
            input.close();
            byte[] bytes = buffer.toByteArray();
            if (bytes.length >= 8 && bytes[6] == 0 && bytes[7] > 64) bytes[7] = 64;
            new ClassReader(bytes).accept(node, 0);
            return node;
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

    public static void main(String[] args) throws Exception {
        Jar patched = new Jar(new File(args[0]));
        Jar mapped = new Jar(new File(args[1]));
        Jar srg = new Jar(new File(args[2]));
        Map<String, ClassNode> srgClasses = new HashMap<String, ClassNode>();
        for (String name : srg.classNames()) {
            ClassNode node = srg.read(name);
            if (node != null) srgClasses.put(name, node);
        }
        BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(args[3]), StandardCharsets.UTF_8));
        int total = 0, changed = 0, same = 0, unmatchedPatched = 0, unmatchedMapped = 0, suspect = 0;
        for (String className : patched.classNames()) {
            if (!className.startsWith("net/minecraft/")) continue;
            ClassNode p = patched.read(className);
            ClassNode m = mapped.read(className);
            ClassNode s = srgClasses.get(className);
            if (m == null || s == null) continue;
            List<MethodNode> pm = p.methods;
            List<MethodNode> mm = m.methods;
            List<MethodNode> sm = s.methods;
            if (mm.size() != sm.size()) {
                System.out.println("WARN mapped/srg method count mismatch " + className + " " + mm.size() + "/" + sm.size());
            }
            int[][] score = new int[pm.size() + 1][mm.size() + 1];
            int[][] takeP = new int[pm.size() + 1][mm.size() + 1];
            int[][] takeM = new int[pm.size() + 1][mm.size() + 1];
            for (int i = 1; i <= pm.size(); i++) {
                score[i][0] = i * -3;
                takeP[i][0] = 1;
            }
            for (int j = 1; j <= mm.size(); j++) {
                score[0][j] = j * -3;
                takeM[0][j] = 1;
            }
            for (int i = 1; i <= pm.size(); i++) {
                MethodNode a = pm.get(i - 1);
                for (int j = 1; j <= mm.size(); j++) {
                    MethodNode b = mm.get(j - 1);
                    int match = a.desc.equals(b.desc) ? (a.name.equals(b.name) ? 9 : 5) : -8;
                    int diagonal = score[i - 1][j - 1] + match;
                    int skipP = score[i - 1][j] - 3;
                    int skipM = score[i][j - 1] - 3;
                    int best = Math.max(diagonal, Math.max(skipP, skipM));
                    score[i][j] = best;
                    if (best == diagonal) {
                        takeP[i][j] = 0; takeM[i][j] = 0;
                    } else if (best == skipP) {
                        takeP[i][j] = 1; takeM[i][j] = 0;
                    } else {
                        takeP[i][j] = 0; takeM[i][j] = 1;
                    }
                }
            }
            int i = pm.size(), j = mm.size();
            boolean[] usedP = new boolean[pm.size()];
            boolean[] usedM = new boolean[mm.size()];
            List<int[]> matches = new ArrayList<int[]>();
            while (i > 0 || j > 0) {
                if (i > 0 && j > 0 && takeP[i][j] == 0 && takeM[i][j] == 0) {
                    i--; j--; usedP[i] = true; usedM[j] = true; matches.add(new int[]{i, j});
                } else if (i > 0 && takeP[i][j] == 1) {
                    i--;
                } else {
                    j--;
                }
            }
            for (int k = matches.size() - 1; k >= 0; k--) {
                int[] pair = matches.get(k);
                MethodNode a = pm.get(pair[0]);
                MethodNode b = mm.get(pair[1]);
                if (!a.desc.equals(b.desc)) {
                    suspect++;
                    System.out.println("SUSPECT " + className + " " + a.name + a.desc + " -> " + b.name + b.desc);
                    continue;
                }
                MethodNode c = pair[1] < sm.size() ? sm.get(pair[1]) : null;
                if (c == null || !c.desc.equals(b.desc)) {
                    System.out.println("WARN srg method missing " + className + " " + b.name + b.desc);
                    continue;
                }
                total++;
                if (a.name.equals(b.name)) {
                    same++;
                } else {
                    changed++;
                    writer.write("MD: " + className + " " + a.name + " " + a.desc + " " + c.name + "\n");
                }
            }
            for (int k = 0; k < pm.size(); k++) if (!usedP[k]) unmatchedPatched++;
            for (int k = 0; k < mm.size(); k++) if (!usedM[k]) unmatchedMapped++;
        }
        writer.close();
        System.out.println("RESULT total=" + total + " changed=" + changed + " same=" + same
                + " unmatchedPatched=" + unmatchedPatched + " unmatchedMapped=" + unmatchedMapped + " suspect=" + suspect);
    }
}
