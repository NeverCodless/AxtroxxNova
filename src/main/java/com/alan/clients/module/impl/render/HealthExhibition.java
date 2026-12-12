package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.MathHelper;

/**
 * Health，移植自 Exhibition：
 * 在快捷栏上方显示数值生命值（含伤害吸收），颜色随血量红→黄→绿变化。
 * 原版还重绘了一遍原版爱心贴图，这里只保留数值部分，避免和 HUD 模块打架。
 */
@ModuleInfo(aliases = {"Health - Exhibition"}, description = "快捷栏上方数值血量（移植自 Exhibition）", category = Category.RENDER)
public final class HealthExhibition extends Module {

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        ScaledResolution resolution = event.getScaledResolution();
        float health = aEg.thePlayer.getHealth() / 2.0F;
        String text = trim(health) + "\u00a7c\u2764";
        float absorption = aEg.thePlayer.getAbsorptionAmount() / 2.0F;
        if (absorption > 0.0F) {
            text += " \u00a7e" + trim(absorption) + "\u00a76\u2764";
        }

        int width = aEg.fontRendererObj.getStringWidth(text);
        float x = resolution.getScaledWidth() / 2.0F - width / 2.0F;
        float y = resolution.getScaledHeight() - 51.0F;
        aEg.fontRendererObj.b(text, x, y, healthColor());
    };

    /** 红→黄→绿：血量比例越高越绿。 */
    private static int healthColor() {
        float max = Math.max(1.0F, aEg.thePlayer.getMaxHealth());
        float progress = MathHelper.clamp_float(aEg.thePlayer.getHealth() / max, 0.0F, 1.0F);
        if (progress > 0.5F) {
            return blend(0xFFFF55, 0x55FF55, (progress - 0.5F) * 2.0F);
        }
        return blend(0xFF5555, 0xFFFF55, progress * 2.0F);
    }

    private static int blend(int from, int to, float progress) {
        int r = (int) (((from >> 16 & 0xFF) * (1.0F - progress)) + ((to >> 16 & 0xFF) * progress));
        int g = (int) (((from >> 8 & 0xFF) * (1.0F - progress)) + ((to >> 8 & 0xFF) * progress));
        int b = (int) (((from & 0xFF) * (1.0F - progress)) + ((to & 0xFF) * progress));
        return r << 16 | g << 8 | b;
    }

    /** 去掉 .0，和 Exhibition 显示一致。 */
    private static String trim(float value) {
        String text = String.format(java.util.Locale.ROOT, "%.1f", value);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
