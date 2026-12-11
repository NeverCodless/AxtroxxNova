package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.ScaledResolution;

import java.awt.Color;

/**
 * LowHpTint，移植自 Evergreen：
 * 血量低于阈值时全屏叠一层淡色警示，越低越浓，平滑过渡。
 * Evergreen 用自带晕影贴图，这里不搬资源，改为整屏半透明色，
 * 层次感弱于原版但观感一致（属于近似实现）。
 * 与 DamageTint 的区别：那个跟随 hurtTime 只闪受击瞬间，这个是低血常驻警示。
 */
@ModuleInfo(aliases = {"LowHpTint - Evergreen"}, description = "低血量屏幕警示（移植自 Evergreen）", category = Category.RENDER)
public final class LowHpTintEvergreen extends Module {

    private final NumberValue health = new NumberValue("Health", this, 5.0, 1.0, 20.0, 1.0);
    private final ColorValue color = new ColorValue("Color", this, new Color(255, 0, 0));
    private final NumberValue animationSpeed = new NumberValue("Animation Speed", this, 10.0, 1.0, 20.0, 1.0);

    private float alpha;
    private int lastAlphaInt = -1;
    private int lastBaseRgb = -1;
    private Color tint;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        float hp = aEg.thePlayer.getHealth();
        float threshold = this.health.wo().floatValue();
        // 原版公式：低于阈值立刻有一层基础浓度（2/阈值），血量越低越浓
        float target = hp <= threshold
                ? Math.min(1.0F, (threshold - hp) / threshold + 2.0F / threshold)
                : 0.0F;
        this.alpha += (target - this.alpha) * (this.animationSpeed.wo().floatValue() / 100.0F);
        if (this.alpha < 0.01F) {
            return;
        }
        int alphaInt = Math.min(255, Math.round(this.alpha * 255.0F * 0.45F));
        Color base = this.color.wo();
        int baseRgb = base.getRGB();
        // 透明度或颜色设置变化时才重建 Color，避免每帧分配
        if (alphaInt != this.lastAlphaInt || baseRgb != this.lastBaseRgb) {
            this.lastAlphaInt = alphaInt;
            this.lastBaseRgb = baseRgb;
            this.tint = new Color(base.getRed(), base.getGreen(), base.getBlue(), alphaInt);
        }
        ScaledResolution resolution = event.getScaledResolution();
        RenderUtil.d(0.0, 0.0, resolution.getScaledWidth(), resolution.getScaledHeight(), this.tint);
    };

    @Override
    public void onDisable() {
        this.alpha = 0.0F;
    }
}