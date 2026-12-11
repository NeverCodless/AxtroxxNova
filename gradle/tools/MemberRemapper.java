import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

public final class MemberRemapper {
    private static final class CustomRemapper extends Remapper {
        private final Map<String, String> classes = new HashMap<String, String>();
        private final Map<String, String> fields = new HashMap<String, String>();
        private final Map<String, String> methods = new HashMap<String, String>();
        private final Map<String, java.util.Set<String>> customFieldsByName = new HashMap<String, java.util.Set<String>>();
        private final Map<String, java.util.Set<String>> customMethodsByNameAndDesc = new HashMap<String, java.util.Set<String>>();
        private final Map<String, List<String>> supertypes = new HashMap<String, List<String>>();

        CustomRemapper(String[] mappingFiles) throws Exception {
            for (String file : mappingFiles) {
                boolean custom = file.contains("rise-custom");
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("CL: ")) {
                            String[] parts = line.split("\\s+");
                            classes.put(parts[1], parts[2]);
                        } else if (line.startsWith("FD: ")) {
                            String[] parts = line.split("\\s+");
                            fields.put(parts[1] + " " + parts[2], parts[3]);
                            if (custom) customFieldsByName.computeIfAbsent(parts[2], key -> new java.util.HashSet<String>()).add(parts[3]);
                        } else if (line.startsWith("MD: ")) {
                            String[] parts = line.split("\\s+");
                            methods.put(parts[1] + " " + parts[2] + " " + parts[3], parts[4]);
                            if (custom) customMethodsByNameAndDesc.computeIfAbsent(parts[2] + " " + parts[3], key -> new java.util.HashSet<String>()).add(parts[4]);
                        }
                    }
                }
            }
            loadHierarchy();
        }

        private void loadHierarchy() {
            try (ZipFile zip = new ZipFile(new File("libs/minecraft-deobf.jar"))) {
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
                    for (String iface : reader.getInterfaces()) parents.add(iface);
                    supertypes.put(reader.getClassName(), parents);
                }
            } catch (Exception ignored) {
            }
        }

        private String lookupMethod(String owner, String name, String descriptor) {
            ArrayDeque<String> queue = new ArrayDeque<String>();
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
            ArrayDeque<String> queue = new ArrayDeque<String>();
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

        @Override
        public String map(String internalName) {
            String mapped = classes.get(internalName);
            return mapped == null ? internalName : mapped;
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            if (!owner.startsWith("net/minecraft/")) return name;
            String mappedOwner = map(owner);
            String mapped = fields.get(mappedOwner + " " + name);
            if (mapped != null) return mapped;
            mapped = lookupField(mappedOwner, name);
            if (mapped != null) return mapped;
            java.util.Set<String> candidates = customFieldsByName.get(name);
            return candidates != null && candidates.size() == 1 ? candidates.iterator().next() : name;
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            if (!owner.startsWith("net/minecraft/")) return name;
            String mappedOwner = map(owner);
            String mappedDesc = mapDesc(descriptor);
            String mapped = methods.get(mappedOwner + " " + name + " " + mappedDesc);
            if (mapped != null) return mapped;
            mapped = lookupMethod(mappedOwner, name, mappedDesc);
            if (mapped != null) return mapped;
            java.util.Set<String> candidates = customMethodsByNameAndDesc.get(name + " " + mappedDesc);
            return candidates != null && candidates.size() == 1 ? candidates.iterator().next() : name;
        }
    }

    public static void main(String[] args) throws Exception {
        if (args.length < 3) throw new IllegalArgumentException("usage: MemberRemapper in.jar out.jar mapping...");
        File input = new File(args[0]);
        File output = new File(args[1]);
        String[] mappings = java.util.Arrays.copyOfRange(args, 2, args.length);
        CustomRemapper remapper = new CustomRemapper(mappings);
        try (ZipInputStream zin = new ZipInputStream(new FileInputStream(input));
             ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(output))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zin.getNextEntry()) != null) {
                byte[] data;
                try (java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream()) {
                    int count;
                    while ((count = zin.read(buffer)) != -1) bytes.write(buffer, 0, count);
                    data = bytes.toByteArray();
                }
                if (entry.getName().endsWith(".class")) {
                    ClassReader reader = new ClassReader(data);
                    ClassWriter writer = new ClassWriter(reader, 0);
                    reader.accept(new ClassRemapper(writer, remapper), 0);
                    data = writer.toByteArray();
                }
                zout.putNextEntry(new ZipEntry(entry.getName()));
                zout.write(data);
                zout.closeEntry();
            }
        }
        System.out.println("Member remap complete: " + output.getAbsolutePath());
    }
}
