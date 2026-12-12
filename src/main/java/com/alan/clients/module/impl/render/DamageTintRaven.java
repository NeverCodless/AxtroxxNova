package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.gui.ScaledResolution;

/**
 * DamageTint，移植自 Raven：
 * 受击时全屏叠一层红色，强度随 hurtTime 线性衰减。
 * 纯客户端渲染，不读不写任何游戏状态。
 */
@ModuleInfo(aliases = {"DamageTint - Raven"}, description = "受击红屏（移植自 Raven）", category = Category.RENDER)
public final class DamageTintRaven extends Module {

    private final NumberValue strength = new NumberValue("Strength", this, 80.0, 10.0, 255.0, 5.0);

    // 受击期间每帧都会重算 alpha；只在 alpha 变化时重建 Color，避免每帧分配
    private int lastAlpha = -1;
    private Color tint = new Color(255, 0, 0, 0);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        int hurtTime = aEg.thePlayer.hurtTime;
        if (hurtTime <= 0) {
            return;
        }
        float progress = hurtTime / (float) Math.max(1, aEg.thePlayer.maxHurtTime);
        int alpha = (int) (this.strength.wo().doubleValue() * progress);
        alpha = Math.max(0, Math.min(255, alpha));
        if (alpha != this.lastAlpha) {
            this.lastAlpha = alpha;
            this.tint = new Color(255, 0, 0, alpha);
        }
        ScaledResolution resolution = event.getScaledResolution();
        RenderUtil.d(0.0, 0.0, resolution.getScaledWidth(), resolution.getScaledHeight(), this.tint);
    };

    @Override
    public void onDisable() {
        this.lastAlpha = -1;
    }
}
