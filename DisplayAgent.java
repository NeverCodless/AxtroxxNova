import java.lang.instrument.*;
import java.lang.reflect.*;
import java.io.*;
import java.util.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

public class DisplayAgent {
    public static void premain(String agentArgs, ClassLoader loader) {
        System.out.println("[DisplayAgent] premain called");
    }

    public static void agentmain(String agentArgs, ClassLoader loader) throws Exception {
        System.out.println("[DisplayAgent] agentmain called");
        Instrumentation inst = getInstrumentation();
        if (inst == null) {
            System.err.println("[DisplayAgent] No Instrumentation available");
            return;
        }

        Class<?> displayClass = null;
        for (Class<?> c : inst.getAllLoadedClasses()) {
            if ("org.lwjgl.opengl.Display".equals(c.getName())) {
                displayClass = c;
                break;
            }
        }

        if (displayClass != null) {
            System.out.println("[DisplayAgent] Patching already-loaded Display class");
            patchDisplay(inst, displayClass);
        } else {
            System.out.println("[DisplayAgent] Adding transformer for future Display class loads");
            inst.addTransformer(new DisplayClassTransformer(), true);
        }
    }

    private static Instrumentation getInstrumentation() throws Exception {
        Field field = Instrumentation.class.getDeclaredField("theInstrumentation");
        field.setAccessible(true);
        return (Instrumentation) field.get(null);
    }

    private static void patchDisplay(Instrumentation inst, Class<?> displayClass) throws Exception {
        byte[] original = readClassFromFile(displayClass);
        byte[] patched = patchDisplayClass(original);
        System.out.println("[DisplayAgent] Patched Display class: " + original.length + " -> " + patched.length);
        inst.redefineClasses(new ClassDefinition(displayClass, patched));
    }

    private static byte[] readClassFromFile(Class<?> clazz) throws IOException {
        String name = clazz.getName().replace('.', '/') + ".class";
        InputStream is = clazz.getClassLoader().getResourceAsStream(name);
        if (is == null) {
            throw new IOException("Cannot find " + name);
        }
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) != -1) baos.write(buf, 0, n);
            return baos.toByteArray();
        }
    }

    private static byte[] patchDisplayClass(byte[] original) {
        ClassReader cr = new ClassReader(original);
        ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor,
                    String signature, String[] exceptions) {
                MethodVisitor mv = cw.visitMethod(access, name, descriptor, signature, exceptions);
                boolean isCreate = "create".equals(name) && !descriptor.contains("(") && descriptor.endsWith(")V");
                boolean isCreateWindow = "createWindow".equals(name) && descriptor.equals("()V");
                if (isCreate || isCreateWindow) {
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        private boolean patched = false;

                        @Override
                        public void visitCode() {
                            super.visitCode();
                            if (!patched) {
                                Label skip = new Label();
                                // Insert: if (isCreated()) return;
                                mv.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/Display", "isCreated", "()Z", false);
                                mv.visitJumpInsn(Opcodes.IFEQ, skip);
                                mv.visitInsn(Opcodes.RETURN);
                                mv.visitLabel(skip);
                                patched = true;
                            }
                        }
                    };
                }
                return mv;
            }
        }, ClassReader.EXPAND_FRAMES);
        return cw.toByteArray();
    }

    public static class DisplayClassTransformer implements ClassFileTransformer {
        @Override
        public byte[] transform(ClassLoader loader, String className,
                                Class<?> classBeingRedefined, ProtectionDomain domain,
                                byte[] classfileBuffer) {
            if (!"org/lwjgl/opengl/Display".equals(className)) {
                return null;
            }
            System.out.println("[DisplayAgent] Transforming Display class");
            return patchDisplayClass(classfileBuffer);
        }
    }
}
