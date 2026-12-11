package com.alan.clients.core;

import net.minecraft.client.Minecraft;

public final class ForgeCompatibility {
    private ForgeCompatibility() {
    }

    public static boolean isUnicode(Minecraft minecraft) {
        return minecraft.getLanguageManager() != null && minecraft.isUnicode();
    }

    public static int getGuiScale(Minecraft minecraft) {
        return minecraft.gameSettings == null ? 0 : minecraft.gameSettings.guiScale;
    }
}
