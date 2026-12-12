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
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;
import java.awt.Color;

/**
 * BreakIndicator，移植自 Augustus：
 * 屏幕显示当前方块的破坏进度百分比，支持背景与位置设置。
 */
@ModuleInfo(aliases = {"BreakIndicator - Augustus"}, description = "破坏进度指示（移植自 Augustus）", category = Category.RENDER)
public final class BreakIndicatorAugustus extends Module {

    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 3.0, 0.1);
    private final NumberValue posX = new NumberValue("PosX", this, 52.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 50.0, 0.0, 100.0, 0.5);
    private final ColorValue color = new ColorValue("Color", this, Color.white);
    private final BooleanValue background = new BooleanValue("Background", this, true);
    // 破坏进度百分比的小数位（对齐参考 DecimalPlaces，0..4）
    private final NumberValue decimalPlaces = new NumberValue("Decimal Places", this, 0.0, 0.0, 4.0, 1.0);
    private final ColorValue backgroundColor = new ColorValue("BackgroundColor", this, new Color(0, 0, 0, 100));

    private int lastDamageBits = Integer.MIN_VALUE;
    private int lastDecimals = -1;
    private String text;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.gameSettings == null || aEg.gameSettings.hideGUI
                || aEg.playerController == null || aEg.objectMouseOver == null
                || !aEg.playerController.isHittingBlock
                || aEg.objectMouseOver.typeOfHit != MovingObjectType.BLOCK) {
            return;
        }
        float damage = aEg.playerController.curBlockDamageMP;
        if (damage <= 0.0F) {
            return;
        }
        // 破坏进度每个 tick 才变一次，相邻帧重复渲染同一数值，缓存格式化结果
        int bits = Float.floatToIntBits(damage);
        int decimals = (int) this.decimalPlaces.wo().intValue();
        if (bits != this.lastDamageBits || decimals != this.lastDecimals || this.text == null) {
            this.lastDamageBits = bits;
            this.lastDecimals = decimals;
            this.text = String.format("%." + decimals + "f%%", damage * 100.0F);
        }
        String text = this.text;
        Font font = FontManager.MAIN.a((int)(14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        int width = font.getStringWidth(text);
        int height = (int)(font.height() * this.scale.wo().floatValue());

        int scaledW = event.getScaledResolution().getScaledWidth();
        int scaledH = event.getScaledResolution().getScaledHeight();
        double drawX = (scaledW - width - (this.background.wo() ? 6 : 0)) * (this.posX.wo().doubleValue() / 100.0);
        double drawY = (scaledH - height - (this.background.wo() ? 4 : 0)) * (this.posY.wo().doubleValue() / 100.0);

        if (this.background.wo()) {
            RenderUtil.d(drawX, drawY, width + 6, height + 4, this.backgroundColor.wo());
        }
        font.b(text, drawX + 3, drawY + 2, this.color.wo().getRGB(), false);
    };
}
