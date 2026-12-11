package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * Coordinates，移植自 Augustus：
 * 屏幕上显示 X/Y/Z 坐标，支持横向纵向偏移与背景开关。
 */
@ModuleInfo(aliases = {"Coordinates - Augustus"}, description = "坐标显示（移植自 Augustus）", category = Category.RENDER)
public final class CoordinatesAugustus extends Module {

    private final NumberValue posX = new NumberValue("PosX", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 2.0, 0.0, 100.0, 0.5);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);
    private final BooleanValue backGround = new BooleanValue("BackGround", this, true);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        int x = net.minecraft.util.MathHelper.floor_double(aEg.thePlayer.posX);
        int y = net.minecraft.util.MathHelper.floor_double(aEg.thePlayer.posY);
        int z = net.minecraft.util.MathHelper.floor_double(aEg.thePlayer.posZ);
        String text = "X: " + x + "  Y: " + y + "  Z: " + z;
        int width = event.getScaledResolution().getScaledWidth();
        int height = event.getScaledResolution().getScaledHeight();
        double drawX = (width - 80.0) * (this.posX.wo().doubleValue() / 100.0);
        double drawY = (height - 12.0) * (this.posY.wo().doubleValue() / 100.0);
        com.alan.clients.util.font.Font font = FontManager.MAIN.a(
                (int)(14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        if (this.backGround.wo()) {
            double textWidth = font.getStringWidth(text);
            com.alan.clients.util.render.RenderUtil.e(drawX - 2.0, drawY - 2.0, textWidth + 4.0, font.height() + 4.0,
                    new java.awt.Color(0, 0, 0, 120));
        }
        font.a(text, drawX, drawY, 0xFFFFFFFF);
    };
}
