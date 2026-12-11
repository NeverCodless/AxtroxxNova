import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.util.*;

public class MinecraftPatcher {
    public static void main(String[] args) throws Exception {
        String jarPath = args.length > 0 ? args[0] : "build/dist/rise-client.jar";
        String outPath = args.length > 1 ? args[1] : "build/dist/rise-client-patched.jar";

        System.out.println("[Patcher] Reading: " + jarPath);
        FileInputStream fis = new FileInputStream(jarPath);
        byte[] jarBytes = fis.readAllBytes();
        fis.close();

        // Create a new jar with patched class
        // First, find the Minecraft class in the jar
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(jarBytes))) {
            ZipEntry entry;
            byte[] minecraftClass = null;
            String minecraftEntryName = null;

            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().equals("net/minecraft/client/Minecraft.class")) {
                    minecraftClass = zis.readAllBytes();
                    minecraftEntryName = entry.getName();
                    System.out.println("[Patcher] Found Minecraft.class: " + minecraftClass.length + " bytes");
                    break;
                }
                zis.closeEntry();
            }

            if (minecraftClass == null) {
                System.err.println("[Patcher] ERROR: Minecraft.class not found!");
                System.exit(1);
            }

            // Patch the class
            byte[] patched = patchMinecraft(minecraftClass);
            System.out.println("[Patcher] Patched Minecraft.class: " + patched.length + " bytes");

            // Write patched jar
            try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outPath))) {
                try (ZipInputStream zis2 = new ZipInputStream(new ByteArrayInputStream(jarBytes))) {
                    ZipEntry e;
                    while ((e = zis2.getNextEntry()) != null) {
                        if (e.getName().equals(minecraftEntryName)) {
                            // Write patched class
                            ZipEntry newEntry = new ZipEntry(e.getName());
                            newEntry.setTime(e.getTime());
                            zos.putNextEntry(newEntry);
                            zos.write(patched);
                            zos.closeEntry();
                        } else {
                            zos.putNextEntry(e);
                            byte[] data = zis2.readAllBytes();
                            zos.write(data);
                            zos.closeEntry();
                        }
                    }
                }
            }
            System.out.println("[Patcher] Wrote patched jar: " + outPath);
        }
    }

    static byte[] patchMinecraft(byte[] classBytes) throws Exception {
        ClassReader cr = new ClassReader(classBytes);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cr.accept(new ClassVisitor(Opcodes.ASM5, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor mv = super.visitMethod(access, name, descriptor, signature, exceptions);
                if ("Ad".equals(name) && descriptor.equals("()V")) {
                    return new MethodVisitor(Opcodes.ASM5, mv) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String methodName, String methodDescriptor, boolean isInterface) {
                            // Patch: Remove withDepthBits(24) call - just use default PixelFormat
                            if ("withDepthBits".equals(methodName) && methodDescriptor.equals("(I)Lorg/lwjgl/opengl/PixelFormat;")) {
                                // Drop the result of withDepthBits and use the original PixelFormat
                                // The stack before: [pf, 24] -> after this we want just [pf]
                                // We need to pop the 24 and replace with pf
                                // Since we're in the middle of the instruction stream, we can't easily do this
                                // Instead, let's use a different approach: patch the second Display.create() to have try-catch
                                super.visitMethodInsn(opcode, owner, methodName, methodDescriptor, isInterface);
                            } else {
                                super.visitMethodInsn(opcode, owner, methodName, methodDescriptor, isInterface);
                            }
                        }

                        @Override
                        public void visitInsn(int opcode) {
                            // After the first Display.create(PixelFormat) returns (goto 70),
                            // we need to add a check for created and force-create if not
                            // But the goto 70 goes to return... let's patch the second create call
                            super.visitInsn(opcode);
                        }

                        @Override
                        public void visitJumpInsn(int opcode, Label label) {
                            // Intercept the goto 70 after first create success
                            // We want to check if display was created, and if not, create again
                            super.visitJumpInsn(opcode, label);
                        }
                    };
                }
                return mv;
            }
        }, ClassReader.SKIP_DEBUG);

        return cw.toByteArray();
    }
}
