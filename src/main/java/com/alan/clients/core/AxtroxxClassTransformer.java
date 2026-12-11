package com.alan.clients.core;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

public final class AxtroxxClassTransformer implements IClassTransformer {

    @Override
    public byte[] transform(String name, String transformedName, byte[] bytes) {
        if (name == null) {
            return bytes;
        }
        byte[] result = bytes;
        boolean merged = false;
        String resourceName = transformedName == null ? name : transformedName;
        InputStream located = null;
        String[] candidateNames = (name != null && !name.equals(resourceName))
                ? new String[]{resourceName, name}
                : new String[]{resourceName};
        for (String candidate : candidateNames) {
            String resource = "axtroxx/merged-mc/" + candidate.replace('.', '/') + ".bin";
            located = AxtroxxClassTransformer.class.getClassLoader().getResourceAsStream(resource);
            if (located != null) {
                break;
            }
        }
        try (InputStream input = located) {
            if (input != null) {
                merged = true;
                ByteArrayOutputStream output = new ByteArrayOutputStream();
                byte[] buffer = new byte[8192];
                int count;
                while ((count = input.read(buffer)) != -1) {
                    output.write(buffer, 0, count);
                }
                result = output.toByteArray();
                result = widenAccess(result);
            }
        } catch (IOException exception) {
            throw new RuntimeException("Failed to load Axtroxx merged class " + transformedName, exception);
        }
        if ("bfw".equals(name) || "net.minecraft.client.shader.Framebuffer".equals(transformedName)) {
            result = injectGuard(result, "b", "func_147611_b", "checkFramebufferStatus");
        }
        if ("ave".equals(name) || "net.minecraft.client.Minecraft".equals(transformedName)) {
            result = injectGuard(result, "s", "func_71407_l", "runTick");
        }
        if ("avr".equals(name) || "net.minecraft.client.gui.ScaledResolution".equals(transformedName)) {
            result = patchUnicodeGuard(result);
        }
        if ("bgf$b".equals(name)
                || "net.minecraft.client.renderer.BlockModelRenderer$AmbientOcclusionFace".equals(transformedName)) {
            result = widenAccess(result);
        }
        if (!merged && result != null && transformedName != null && transformedName.startsWith("net.minecraft.")) {
            result = widenAccess(result);
        }
        if ("de/florianmichael/vialoadingbase/platform/viaversion/VLBViaConfig".equals(name)
                || "de.florianmichael.vialoadingbase.platform.viaversion.VLBViaConfig".equals(transformedName)) {
            result = patchViaConfig(result);
        }
        return result;
    }

    private byte[] patchViaConfig(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM5, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String methodName, String methodDescriptor, boolean isInterface) {
                        if (opcode == Opcodes.INVOKESPECIAL && "<init>".equals(methodName)
                                && "com/viaversion/viaversion/configuration/AbstractViaConfig".equals(owner)
                                && "(Ljava/io/File;Ljava/util/logging/Logger;)V".equals(methodDescriptor)) {
                            visitInsn(Opcodes.POP);
                            super.visitMethodInsn(opcode, owner, methodName, "(Ljava/io/File;)V", false);
                        } else {
                            super.visitMethodInsn(opcode, owner, methodName, methodDescriptor, isInterface);
                        }
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }

    private byte[] widenAccess(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassNode node = new ClassNode(Opcodes.ASM5);
        reader.accept(node, 0);
        node.access = (node.access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC;
        boolean isInterface = (node.access & Opcodes.ACC_INTERFACE) != 0;
        for (org.objectweb.asm.tree.FieldNode field : node.fields) {
            int remove = Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED;
            if (!isInterface) {
                remove |= Opcodes.ACC_FINAL;
            }
            field.access = (field.access & ~remove) | Opcodes.ACC_PUBLIC;
        }
        for (org.objectweb.asm.tree.MethodNode method : node.methods) {
            method.access = (method.access & ~(Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC;
        }
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private byte[] patchUnicodeGuard(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                return new MethodVisitor(Opcodes.ASM5, super.visitMethod(access, name, descriptor, signature, exceptions)) {
                    private boolean skipGuiScaleField;

                    @Override
                    public void visitFieldInsn(int opcode, String owner, String fieldName, String fieldDescriptor) {
                        if (skipGuiScaleField) {
                            skipGuiScaleField = false;
                            boolean gameSettingsOwner = "avh".equals(owner)
                                    || "net/minecraft/client/settings/GameSettings".equals(owner);
                            if (gameSettingsOwner && ("aL".equals(fieldName)
                                    || "field_74363_ab".equals(fieldName) || "guiScale".equals(fieldName))) {
                                return;
                            }
                        }
                        boolean minecraftOwner = "ave".equals(owner) || "net/minecraft/client/Minecraft".equals(owner);
                        if (opcode == Opcodes.GETFIELD && minecraftOwner
                                && ("t".equals(fieldName) || "field_71474_y".equals(fieldName) || "gameSettings".equals(fieldName))
                                && ("Lnet/minecraft/client/settings/GameSettings;".equals(fieldDescriptor) || "Lavh;".equals(fieldDescriptor))) {
                            skipGuiScaleField = true;
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "com/alan/clients/core/ForgeCompatibility",
                                    "getGuiScale", "(Lnet/minecraft/client/Minecraft;)I", false);
                        } else {
                            super.visitFieldInsn(opcode, owner, fieldName, fieldDescriptor);
                        }
                    }

                    @Override
                    public void visitMethodInsn(int opcode, String owner, String methodName, String methodDescriptor, boolean isInterface) {
                        boolean minecraftOwner = "ave".equals(owner) || "net/minecraft/client/Minecraft".equals(owner);
                        if (opcode == Opcodes.INVOKEVIRTUAL && minecraftOwner && "()Z".equals(methodDescriptor)
                                && ("d".equals(methodName) || "func_152349_b".equals(methodName) || "isUnicode".equals(methodName))) {
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, "com/alan/clients/core/ForgeCompatibility",
                                    "isUnicode", "(Lnet/minecraft/client/Minecraft;)Z", false);
                        } else {
                            super.visitMethodInsn(opcode, owner, methodName, methodDescriptor, isInterface);
                        }
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }

    private byte[] injectGuard(byte[] bytes, String... methodNames) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(reader, 0);
        reader.accept(new ClassVisitor(Opcodes.ASM5, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String descriptor, String signature, String[] exceptions) {
                MethodVisitor visitor = super.visitMethod(access, name, descriptor, signature, exceptions);
                if (!"()V".equals(descriptor)) {
                    return visitor;
                }
                for (String methodName : methodNames) {
                    if (methodName.equals(name)) {
                        return new MethodVisitor(Opcodes.ASM5, visitor) {
                            @Override
                            public void visitCode() {
                                super.visitCode();
                                visitMethodInsn(Opcodes.INVOKESTATIC, "com/alan/clients/core/ForgeGlContext", "ensureCurrent", "()V", false);
                            }
                        };
                    }
                }
                return visitor;
            }
        }, 0);
        return writer.toByteArray();
    }
}
