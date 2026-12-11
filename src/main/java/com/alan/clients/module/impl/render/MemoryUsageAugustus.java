package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.NumberValue;

/**
 * MemoryUsage，移植自 Augustus：
 * HUD 显示 JVM 堆内存占用（已用 / 上限，MB）。纯 Runtime 统计，跨平台安全。
 */
@ModuleInfo(aliases = {"MemoryUsage - Augustus"}, description = "内存占用显示（MB）", category = Category.RENDER)
public final class MemoryUsageAugustus extends Module {

    private final NumberValue posX = new NumberValue("PosX", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 14.0, 0.0, 100.0, 0.5);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
        long max = runtime.maxMemory() / (1024L * 1024L);
        String text = "Mem: " + used + " / " + max + " MB";
        int width = event.getScaledResolution().getScaledWidth();
        int height = event.getScaledResolution().getScaledHeight();
        double drawX = (width - 120.0) * (this.posX.wo().doubleValue() / 100.0);
        double drawY = (height - 12.0) * (this.posY.wo().doubleValue() / 100.0);
        Font font = FontManager.MAIN.a((int) (14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        font.a(text, drawX, drawY, 0xFFFFFFFF);
    };
}