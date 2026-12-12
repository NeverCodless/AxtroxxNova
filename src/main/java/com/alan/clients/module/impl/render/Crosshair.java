package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import net.minecraft.client.gui.Gui;

/** Augustus 风格自定义准星；只替换本地绘制，不改服务端朝向。 */
@ModuleInfo(aliases = {"Crosshair"}, description = "自定义准星与命中反馈（Augustus 参考）", category = Category.RENDER)
public final class Crosshair extends Module {
    private static Crosshair instance;
    private boolean lastReplaces;
    private final ModeValue shape = new ModeValue("Shape", this)
            .add(new SubMode("Cross")).add(new SubMode("T")).add(new SubMode("Dot")).setDefault("Cross");
    private final NumberValue length = new NumberValue("Length", this, 7.0, 2.0, 20.0, 1.0);
    private final NumberValue thickness = new NumberValue("Thickness", this, 1.0, 1.0, 5.0, 1.0);
    private final NumberValue gap = new NumberValue("Gap", this, 3.0, 0.0, 12.0, 1.0);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 3.0, 0.1);
    private final ColorValue color = new ColorValue("Color", this, Color.WHITE);
    private final BooleanValue shadow = new BooleanValue("Shadow", this, true);
    private final BooleanValue hitFeedback = new BooleanValue("Hit Feedback", this, true);
    private final BooleanValue rainbow = new BooleanValue("Rainbow", this, false);
    private final BooleanValue thirdPerson = new BooleanValue("Third Person", this, false);
    private long hitUntil;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (!event.isCancelled() && this.hitFeedback.wo()) {
            this.hitUntil = System.currentTimeMillis() + 180L;
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        boolean rendering = this.canRender();
        if (rendering != this.lastReplaces) {
            com.alan.clients.ui.ingame.GuiIngameCache.dirty = true;
            this.lastReplaces = rendering;
        }
        if (!rendering) {
            return;
        }
        float centerX = event.getScaledResolution().getScaledWidth() / 2.0F;
        float centerY = event.getScaledResolution().getScaledHeight() / 2.0F;
        float unit = this.scale.wo().floatValue();
        float lineLength = this.length.wo().floatValue() * unit;
        float lineWidth = this.thickness.wo().floatValue() * unit;
        float hit = this.hitFeedback.wo() ? Math.max(0.0F, Math.min(1.0F,
                (this.hitUntil - System.currentTimeMillis()) / 180.0F)) : 0.0F;
        float centerGap = (this.gap.wo().floatValue() + hit * 3.0F) * unit;
        int base;
        if (this.rainbow.wo()) {
            // 色相随时间循环（参考 Augustus CrossHair Rainbow）
            float hue = (System.currentTimeMillis() % 3000L) / 3000.0F;
            base = 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 1.0F, 1.0F);
        } else {
            base = this.color.wo().getRGB();
        }
        int red = (int)(((base >> 16) & 0xFF) * (1.0F - hit) + 255.0F * hit);
        int green = (int)(((base >> 8) & 0xFF) * (1.0F - hit) + 255.0F * hit);
        int blue = (int)((base & 0xFF) * (1.0F - hit) + 255.0F * hit);
        int rgb = 0xFF000000 | (red << 16) | (green << 8) | blue;
        String mode = this.shape.wo().getName();
        if (this.shadow.wo()) {
            draw(mode, centerX + unit, centerY + unit, centerGap, lineLength, lineWidth, 0x80000000);
        }
        draw(mode, centerX, centerY, centerGap, lineLength, lineWidth, rgb);
    };

    private void draw(String mode, float x, float y, float gap, float length, float width, int rgb) {
        if ("Dot".equals(mode)) {
            Gui.drawRect((int)(x - width), (int)(y - width), (int)(x + width), (int)(y + width), rgb);
            return;
        }
        Gui.drawRect((int)(x - gap - length), (int)(y - width / 2.0F),
                (int)(x - gap), (int)(y + width / 2.0F), rgb);
        Gui.drawRect((int)(x + gap), (int)(y - width / 2.0F),
                (int)(x + gap + length), (int)(y + width / 2.0F), rgb);
        Gui.drawRect((int)(x - width / 2.0F), (int)(y - gap - length),
                (int)(x + width / 2.0F), (int)(y - gap), rgb);
        if (!"T".equals(mode)) {
            Gui.drawRect((int)(x - width / 2.0F), (int)(y + gap),
                    (int)(x + width / 2.0F), (int)(y + gap + length), rgb);
        }
    }

    public static boolean replacesVanilla() {
        return instance != null && instance.canRender();
    }

    private boolean canRender() {
        return this.isEnabled() && aEg.thePlayer != null && aEg.theWorld != null
                && aEg.gameSettings != null && !aEg.gameSettings.hideGUI
                && aEg.currentScreen == null && aEg.ingameGUI != null
                && aEg.ingameGUI.showCrosshair()
                && (aEg.gameSettings.thirdPersonView == 0.0F || this.thirdPerson.wo());
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.hitUntil = 0L;

    public Crosshair() {
        instance = this;
    }

    @Override
    public void onEnable() {
        this.hitUntil = 0L;
        this.lastReplaces = false;
        com.alan.clients.ui.ingame.GuiIngameCache.dirty = true;
    }

    @Override
    public void onDisable() {
        if (instance == this) {
            instance = null;
        }
        this.hitUntil = 0L;
        this.lastReplaces = false;
        com.alan.clients.ui.ingame.GuiIngameCache.dirty = true;
    }
}
