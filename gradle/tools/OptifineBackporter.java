import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

public final class OptifineBackporter {
    private static void fixBufferReturns(ClassNode node) {
        for (org.objectweb.asm.tree.MethodNode method : node.methods) {
            for (AbstractInsnNode instruction : method.instructions.toArray()) {
                if (!(instruction instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) instruction;
                if (!call.owner.startsWith("java/nio/")) continue;
                if (!("position".equals(call.name) || "limit".equals(call.name) || "flip".equals(call.name)
                        || "clear".equals(call.name) || "rewind".equals(call.name)
                        || "mark".equals(call.name) || "reset".equals(call.name))) continue;
                Type result = Type.getReturnType(call.desc);
                if (result.getSort() != Type.OBJECT || !result.getInternalName().startsWith("java/nio/")
                        || "java/nio/Buffer".equals(result.getInternalName())) continue;
                String concrete = result.getInternalName();
                call.desc = call.desc.substring(0, call.desc.indexOf(')') + 1) + "Ljava/nio/Buffer;";
                method.instructions.insert(call, new TypeInsnNode(Opcodes.CHECKCAST, concrete));
            }
        }
    }

    public static void main(String[] args) throws Exception {
        File input = new File(args[0]);
        File output = new File(args[1]);
        int classes = 0;
        int concats = 0;
        try (ZipInputStream zin = new ZipInputStream(new FileInputStream(input));
             ZipOutputStream zout = new ZipOutputStream(new FileOutputStream(output))) {
            ZipEntry entry;
            byte[] buffer = new byte[8192];
            while ((entry = zin.getNextEntry()) != null) {
                if (entry.isDirectory()) continue;
                byte[] data;
                java.io.ByteArrayOutputStream outputBytes = new java.io.ByteArrayOutputStream();
                int count;
                while ((count = zin.read(buffer)) != -1) outputBytes.write(buffer, 0, count);
                data = outputBytes.toByteArray();
                if (entry.getName().endsWith(".class")) {
                    if (data.length >= 8 && data[6] == 0 && data[7] > 64) data[7] = 64;
                    ClassReader reader = new ClassReader(data);
                    ClassNode node = new ClassNode(Opcodes.ASM9);
                    reader.accept(node, 0);
                    node.version = Opcodes.V1_8;
                    concats += McpCoreMerger.downgradeStringConcat(node);
                    fixBufferReturns(node);
                    ClassWriter writer = new ClassWriter(0);
                    node.accept(writer);
                    data = writer.toByteArray();
                    classes++;
                }
                zout.putNextEntry(new ZipEntry(entry.getName()));
                zout.write(data);
                zout.closeEntry();
            }
        }
        System.out.println("OptiFine backport complete: classes=" + classes + " string_concats=" + concats);
    }
}
