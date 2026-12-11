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
import com.alan.clients.util.math.MathUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;

/**
 * HealthDisplay，移植自 Augustus：
 * 在屏幕显示当前生命值（可包含吸收伤害值），支持单独显示或合并显示。
 */
@ModuleInfo(aliases = {"HealthDisplay - Augustus"}, description = "生命值显示（移植自 Augustus）", category = Category.RENDER)
public final class HealthDisplayAugustus extends Module {

    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);
    private final NumberValue posX = new NumberValue("PosX", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue decimalPlaces = new NumberValue("DecimalPlaces", this, 1.0, 0.0, 3.0, 1.0);
    private final NumberValue spacing = new NumberValue("Spacing", this, 4.0, 0.0, 10.0, 0.5);
    private final BooleanValue fontShadow = new BooleanValue("FontShadow", this, true);
    private final BooleanValue background = new BooleanValue("Background", this, true);
    private final ColorValue backgroundColor = new ColorValue("BackgroundColor", this, new Color(0, 0, 0, 150));
    private final ColorValue textColor = new ColorValue("TextColor", this, Color.green);
    private final ColorValue heartColor = new ColorValue("HeartColor", this, Color.red);
    private final ModeValue absorptionMode = new ModeValue("AbsorptionMode", this)
            .add(new SubMode("Combined"))
            .add(new SubMode("Separate"))
            .add(new SubMode("Hidden"))
            .setDefault("Combined");
    private final ColorValue absorptionTextColor = new ColorValue("AbsorptionTextColor", this, Color.orange);
    private final ColorValue absorptionHeartColor = new ColorValue("AbsorptionHeartColor", this, Color.yellow);

    private static final String HEART = "❤";

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }

        Font font = FontManager.MAIN.a((int)(14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        int heartWidth = font.getStringWidth(HEART);

        String healthText;
        String absorptionText = null;
        int absorptionTextWidth = 0;
        boolean separate = "Separate".equals(this.absorptionMode.wo().getName());
        float health = aEg.thePlayer.getHealth();
        float absorption = aEg.thePlayer.getAbsorptionAmount();

        if (separate) {
            healthText = String.valueOf(MathUtil.round(health, this.decimalPlaces.wo().intValue()));
            absorptionText = String.valueOf(MathUtil.round(absorption, this.decimalPlaces.wo().intValue()));
            absorptionTextWidth = font.getStringWidth(absorptionText) + this.spacing.wo().intValue();
        } else {
            float value = health + ("Combined".equals(this.absorptionMode.wo().getName()) ? absorption : 0.0F);
            healthText = String.valueOf(MathUtil.round(value, this.decimalPlaces.wo().intValue()));
        }

        boolean showAbsorption = separate && absorption > 0.0F;
        int healthWidth = font.getStringWidth(healthText) + this.spacing.wo().intValue();
        double heartOffset = heartWidth;
        double absorptionOffset = showAbsorption ? this.spacing.wo().intValue() * 2.0 + absorptionTextWidth + heartWidth : 0.0;
        double totalWidth = healthWidth + heartOffset + absorptionOffset;
        double height = font.height();

        int scaledW = event.getScaledResolution().getScaledWidth();
        int scaledH = event.getScaledResolution().getScaledHeight();
        double drawX = (scaledW - totalWidth - (this.background.wo() ? 7 : 0)) * (this.posX.wo().doubleValue() / 100.0);
        double drawY = (scaledH - height - (this.background.wo() ? 6 : 0)) * (this.posY.wo().doubleValue() / 100.0);

        if (this.background.wo()) {
            RenderUtil.d(drawX, drawY, totalWidth + 7, height + 6, this.backgroundColor.wo());
        }

        int textColor = this.textColor.wo().getRGB();
        int shadow = this.fontShadow.wo() ? -1 : 0;
        font.b(healthText, drawX + 4, drawY + 3, textColor, shadow != 0);
        font.b(HEART, drawX + 4 + healthWidth, drawY + 2, this.heartColor.wo().getRGB(), shadow != 0);

        if (showAbsorption) {
            double absX = drawX + 4 + healthWidth + heartWidth + this.spacing.wo().intValue() * 2.0;
            font.b(absorptionText, absX, drawY + 3, this.absorptionTextColor.wo().getRGB(), shadow != 0);
            font.b(HEART, absX + absorptionTextWidth, drawY + 2, this.absorptionHeartColor.wo().getRGB(), shadow != 0);
        }
    };
}
