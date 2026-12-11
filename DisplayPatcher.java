import java.lang.instrument.*;
import java.lang.reflect.*;
import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;

public class DisplayPatcher implements AgentClassLoader {
    private static ClassLoader agentClassLoader;

    public static void premain(String agentArgs, ClassLoader loader) {
        System.out.println("[Patcher] premain called");
    }

    public static void agentmain(String agentArgs, ClassLoader loader) throws Exception {
        System.out.println("[Patcher] agentmain called, loader=" + loader);
        agentClassLoader = loader;
        Instrumentation inst = getInstrumentation();
        if (inst != null) {
            patchDisplay(inst);
        } else {
            System.err.println("[Patcher] No Instrumentation available");
        }
    }

    private static Instrumentation getInstrumentation() throws Exception {
        Field field = Instrumentation.class.getDeclaredField("theInstrumentation");
        field.setAccessible(true);
        return (Instrumentation) field.get(null);
    }

    private static void patchDisplay(Instrumentation inst) throws Exception {
        System.out.println("[Patcher] Patching Display.create()...");
        inst.addTransformer(new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String className,
                                    Class<?> classBeingRedefined, ProtectionDomain domain,
                                    byte[] classfileBuffer) {
                if (!"org/lwjgl/opengl/Display".equals(className)) {
                    return null;
                }
                System.out.println("[Patcher] Transforming Display.class");
                return patchDisplayClass(classfileBuffer);
            }
        }, true);

        for (Class<?> c : inst.getAllLoadedClasses()) {
            if ("org/lwjgl/opengl/Display".equals(c.getName())) {
                System.out.println("[Patcher] Redefining Display class...");
                inst.redefineClasses(new ClassDefinition(c, patchDisplayClass(
                    c.getClassLoader().getResourceAsStream("org/lwjgl/opengl/Display.class")
                        .readAllBytes())));
                break;
            }
        }
    }

    private static byte[] patchDisplayClass(byte[] original) {
        ClassReader cr = new ClassReader(original);
        ClassWriter cw = new ClassWriter(cr, ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS);
        MethodVisitor mv;

        cr.accept(new ClassVisitor(Opcodes.ASM9, cw) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor,
                    String signature, String[] exceptions) {
                MethodVisitor mv = cw.visitMethod(access, name, descriptor, signature, exceptions);
                if (("create".equals(name) || "createWindow".equals(name)) && descriptor.contains("V") && !descriptor.contains("(")) {
                    return new MethodVisitor(Opcodes.ASM9, mv) {
                        @Override
                        public void visitCode() {
                            super.visitCode();
                            mv.visitVarInsn(Opcodes.ALOAD, 0);
                            mv.visitMethodInsn(Opcodes.INVOKESTATIC, "LaunchBridge", "isWindowCreated", "()Z", false);
                            LabelNode skip = new LabelNode();
                            mv.visitJumpInsn(Opcodes.IFEQ, skip);
                            mv.visitInsn(Opcodes.RETURN);
                            mv.visitLabel(skip);
                        }
                    };
                }
                return mv;
            }
        }, ClassReader.EXPAND_FRAMES);

        return cw.toByteArray();
    }

    @Override
    public Class<?> loadClass(String name) throws ClassNotFoundException {
        if (agentClassLoader != null) {
            return agentClassLoader.loadClass(name);
        }
        return Class.forName(name);
    }
}
