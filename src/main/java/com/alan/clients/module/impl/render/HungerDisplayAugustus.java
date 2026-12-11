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
 * HungerDisplay，移植自 Augustus：
 * 屏幕显示饱食度 / 生命 / 伤害吸收的数值，便于白眼快速读数。
 */
@ModuleInfo(aliases = {"HungerDisplay - Augustus"}, description = "饱食度/生命数值显示", category = Category.RENDER)
public final class HungerDisplayAugustus extends Module {

    private final NumberValue posX = new NumberValue("PosX", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 6.0, 0.0, 100.0, 0.5);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);

    private int lastFood = Integer.MIN_VALUE;
    private float lastHealth = Float.NaN;
    private float lastAbsorption = Float.NaN;
    private String text;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        int food = aEg.thePlayer.getFoodStats().getFoodLevel();
        float health = aEg.thePlayer.getHealth();
        float absorption = aEg.thePlayer.getAbsorptionAmount();
        // 数值不变就复用上次格式化的文本，避免每帧 String.format
        if (food != this.lastFood || health != this.lastHealth || absorption != this.lastAbsorption || this.text == null) {
            this.lastFood = food;
            this.lastHealth = health;
            this.lastAbsorption = absorption;
            this.text = absorption > 0.0F
                    ? String.format(java.util.Locale.ROOT, "Food: %d  HP: %.1f (+%.1f)", food, health, absorption)
                    : String.format(java.util.Locale.ROOT, "Food: %d  HP: %.1f", food, health);
        }
        String text = this.text;
        int width = event.getScaledResolution().getScaledWidth();
        int height = event.getScaledResolution().getScaledHeight();
        double drawX = (width - 120.0) * (this.posX.wo().doubleValue() / 100.0);
        double drawY = (height - 12.0) * (this.posY.wo().doubleValue() / 100.0);
        Font font = FontManager.MAIN.a((int) (14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        font.a(text, drawX, drawY, 0xFFFFFFFF);
    };
}