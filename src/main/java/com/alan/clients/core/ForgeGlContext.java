package com.alan.clients.core;

import org.lwjgl.opengl.Display;

public final class ForgeGlContext {
    private static final boolean MAC_OS = System.getProperty("os.name").toLowerCase().contains("mac");
    private static boolean warned;

    private ForgeGlContext() {
    }

    public static void ensureCurrent() {
        if (!MAC_OS || !Display.isCreated()) {
            return;
        }
        try {
            if (!Display.isCurrent()) {
                Display.makeCurrent();
            }
        } catch (Throwable throwable) {
            // Injected at Minecraft.runTick head: never take the whole client down on a transient
            // context-restore hiccup. Log once and let the next tick retry.
            if (!warned) {
                warned = true;
                System.err.println("[Axtroxx] macOS GL context restore failed: " + throwable);
            }
        }
    }
}
