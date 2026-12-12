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
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * WaterMark，移植自 Myau：
 * 左上角水印，显示客户端名、FPS 与延迟。使用 Axtroxx 品牌名。
 */
@ModuleInfo(aliases = {"WaterMark - Myau"}, description = "FPS/延迟水印（移植自 Myau）", category = Category.RENDER)
public final class WaterMarkMyau extends Module {
    private long nextTextRefresh;
    private String cachedText = "Axtroxx [0 FPS] [0 ms]";

    private final NumberValue posX = new NumberValue("PosX", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        // 每帧拼接 + 查 tab 列表有成本；300ms 刷新一次缓存文本
        long nowMs = System.currentTimeMillis();
        if (nowMs >= this.nextTextRefresh) {
            this.nextTextRefresh = nowMs + 300L;
            int fps = Minecraft.getDebugFPS();
            int ping = 0;
            if (aEg.thePlayer != null && aEg.theWorld != null && aEg.getNetHandler() != null) {
                NetworkPlayerInfo info = aEg.getNetHandler().getPlayerInfo(aEg.thePlayer.getUniqueID());
                if (info != null) {
                    ping = info.getResponseTime();
                }
            }
            this.cachedText = "Axtroxx [" + fps + " FPS] [" + ping + " ms]";
        }
        String text = this.cachedText;
        int width = event.getScaledResolution().getScaledWidth();
        int height = event.getScaledResolution().getScaledHeight();
        double x = (width - 140.0) * (this.posX.wo().doubleValue() / 100.0);
        double y = (height - 14.0) * (this.posY.wo().doubleValue() / 100.0);
        Font font = FontManager.MAIN.a((int) (18.0 * this.scale.wo().floatValue()), FontWeight.MEDIUM);
        font.a(text, x, y, 0xFFFFFFFF);
    };
}