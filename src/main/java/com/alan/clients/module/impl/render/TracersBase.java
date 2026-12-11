package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;

/** 各客户端 Tracers 的公共底座 */
public abstract class TracersBase extends Module {

    protected final BooleanValue players = new BooleanValue("Players", this, true);
    protected final BooleanValue invisible = new BooleanValue("Invisibles", this, false);
    protected final NumberValue width = new NumberValue("Width", this, 1.5, 0.5, 4.0, 0.1);

    private ColorValue color;
    /** 渐变模式：用主题双色按距离插值（合并自旧 Tracers 模块的外观） */
    protected final BooleanValue gradient = new BooleanValue("Gradient", this, false);

    protected TracersBase(int rgb) {
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        aEg.entityRenderer.orientCamera(aEg.timer.bWm);
        RenderUtil.color(Color.WHITE);

        for (Entity entity : TargetComponent.renderCached(this.players.wo(), this.invisible.wo(), false, false, false)) {
            if (entity == aEg.thePlayer || entity.isDead || Client.a.getBotManager().a(entity)) {
                continue;
            }
            double x = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * event.getPartialTicks();
            double y = entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * event.getPartialTicks() + 1.62;
            double z = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * event.getPartialTicks();
            Color drawColor = this.gradient.wo()
                    ? ColorUtil.withAlpha(ColorUtil.a(this.rz().rB(), this.rz().rA(), Math.min(1.0F, aEg.thePlayer.getDistanceToEntity(entity) / 50.0F)), 128)
                    : ColorUtil.withAlpha(this.color.wo(), 160);
            RenderUtil.drawLine(RenderManager.bUO, RenderManager.bUP + aEg.thePlayer.getEyeHeight(), RenderManager.bUQ,
                    x, y, z, drawColor, this.width.wo().floatValue());
        }

        GlStateManager.resetColor();
        GlStateManager.popMatrix();
    };
}
