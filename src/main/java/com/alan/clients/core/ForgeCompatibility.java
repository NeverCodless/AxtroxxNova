package com.alan.clients.core;

import net.minecraft.client.Minecraft;

public final class ForgeCompatibility {
    private ForgeCompatibility() {
    }

    public static boolean isUnicode(Minecraft minecraft) {
        if (minecraft == null || minecraft.getLanguageManager() == null) {
            return false;
        }
        try {
            return minecraft.isUnicode();
        } catch (Throwable throwable) {
            return false;
        }
    }

    public static int getGuiScale(Minecraft minecraft) {
        try {
            return minecraft == null || minecraft.gameSettings == null ? 0 : minecraft.gameSettings.guiScale;
        } catch (Throwable throwable) {
            return 0;
        }
    }
}
