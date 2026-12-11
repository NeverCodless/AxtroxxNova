import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

public final class NotchRemapper {
    private static final class NotchMap extends Remapper {
        private final Map<String, String> classes = new HashMap<String, String>();
        private final Map<String, String> fields = new HashMap<String, String>();
        private final Map<String, String> methods = new HashMap<String, String>();
        private final Pattern descriptorType = Pattern.compile("L([^;]+);");

        NotchMap(String[] files) throws Exception {
            for (String file : files) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("CL: ")) {
                            String[] p = line.split("\\s+");
                            classes.put(p[1], p[2]);
                        } else if (line.startsWith("FD: ")) {
                            String[] p = line.split("\\s+");
                            fields.put(p[1] + " " + p[2], p[3]);
                        } else if (line.startsWith("MD: ")) {
                            String[] p = line.split("\\s+");
                            methods.put(p[1] + " " + p[2] + " " + p[3], p[4]);
                        }
                    }
                }
            }
        }

        private String mapDescriptorToOfficial(String descriptor) {
            Matcher matcher = descriptorType.matcher(descriptor);
            StringBuffer output = new StringBuffer();
            while (matcher.find()) {
                String named = matcher.group(1);
                String official = classes.get(named);
                matcher.appendReplacement(output, Matcher.quoteReplacement("L" + (official == null ? named : official) + ";"));
            }
            matcher.appendTail(output);
            return output.toString();
        }

        @Override
        public String map(String internalName) {
            String mapped = classes.get(internalName);
            return mapped == null ? internalName : mapped;
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            String mapped = fields.get(owner + " " + name);
            return mapped == null ? name : mapped;
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            String mapped = methods.get(owner + " " + name + " " + mapDescriptorToOfficial(descriptor));
            if (mapped == null) mapped = methods.get(owner + " " + name + " " + descriptor);
            return mapped == null ? name : mapped;
        }
    }

    public static void main(String[] args) throws Exception {
        File input = new File(args[0]);
        File output = new File(args[1]);
        String[] mappings = java.util.Arrays.copyOfRange(args, 2, args.length);
        NotchMap remapper = new NotchMap(mappings);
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
                String name = entry.getName();
                if (name.startsWith("axtroxx/merged-mc/") && name.endsWith(".bin")) {
                    ClassReader reader = new ClassReader(data);
                    ClassWriter writer = new ClassWriter(reader, 0);
                    reader.accept(new ClassRemapper(writer, remapper), 0);
                    String target = name.replace("axtroxx/merged-mc/", "axtroxx/merged-mc-notch/");
                    zout.putNextEntry(new ZipEntry(target));
                    zout.write(writer.toByteArray());
                    zout.closeEntry();
                } else if (name.endsWith(".class")) {
                    ClassReader reader = new ClassReader(data);
                    ClassWriter writer = new ClassWriter(reader, 0);
                    reader.accept(new ClassRemapper(writer, remapper), 0);
                    zout.putNextEntry(new ZipEntry(name));
                    zout.write(writer.toByteArray());
                    zout.closeEntry();
                } else {
                    zout.putNextEntry(new ZipEntry(name));
                    zout.write(data);
                    zout.closeEntry();
                }
            }
        }
        System.out.println("Notch remap complete: " + output.getAbsolutePath());
    }
}
