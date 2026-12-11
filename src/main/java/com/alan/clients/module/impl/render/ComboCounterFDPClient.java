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
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.EntityLivingBase;

import java.awt.Color;

/**
 * ComboCounter，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 连续命中同一目标时累加连击数，换目标或超时清零，HUD 显示 "Nx"。
 * 用本项目的 AttackEvent（只给 EntityLivingBase），位置三档 + 彩虹色可选。
 */
@ModuleInfo(aliases = {"ComboCounter - FDPClient"}, description = "连击计数 HUD（移植自 FDPClient）", category = Category.RENDER)
public final class ComboCounterFDPClient extends Module {

    private final ModeValue position = new ModeValue("Position", this)
            .add(new SubMode("CenterBelow")).add(new SubMode("TopLeft")).add(new SubMode("TopRight"))
            .setDefault("CenterBelow");
    private final NumberValue resetTime = new NumberValue("Reset Time", this, 3000.0, 500.0, 10000.0, 100.0);
    private final BooleanValue rainbow = new BooleanValue("Rainbow", this, false);
    private final ColorValue staticColor = new ColorValue("Color", this, new Color(90, 255, 120));

    private int combo;
    private EntityLivingBase lastTarget;
    private long lastHit;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        EntityLivingBase target = event.getLiving();
        if (target == null) {
            return;
        }
        if (target != this.lastTarget) {
            this.combo = 0;
        }
        this.combo++;
        this.lastTarget = target;
        this.lastHit = System.currentTimeMillis();
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        if (System.currentTimeMillis() - this.lastHit > this.resetTime.wo().longValue()) {
            this.combo = 0;
        }
        if (this.combo <= 0) {
            return;
        }
        ScaledResolution resolution = event.getScaledResolution();
        String text = this.combo + "x";
        int width = aEg.fontRendererObj.getStringWidth(text);
        int rgb = this.rainbow.wo()
                ? Color.HSBtoRGB((System.currentTimeMillis() % 2000L) / 2000.0F, 0.7F, 1.0F)
                : this.staticColor.wo().getRGB();
        float x;
        float y;
        switch (this.position.wo().getName()) {
            case "TopLeft": {
                x = 4.0F;
                y = 4.0F;
            
                break;
            }
            case "TopRight": {
                x = resolution.getScaledWidth() - width - 4.0F;
                y = 4.0F;
            
                break;
            }
            default: {
                x = resolution.getScaledWidth() / 2.0F - width / 2.0F;
                y = resolution.getScaledHeight() / 2.0F + 12.0F;
            
                break;
            }
        }
        aEg.fontRendererObj.b(text, x, y, rgb);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 换世界清掉旧实体引用，避免钉住旧 World 无法 GC
        this.combo = 0;
        this.lastTarget = null;
        this.lastHit = 0L;
    };

    @Override
    public void onDisable() {
        this.combo = 0;
        this.lastTarget = null;
    }
}