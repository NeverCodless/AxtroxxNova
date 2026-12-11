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
import net.minecraft.entity.Entity;
import org.lwjgl.opengl.GL11;

/**
 * Chams 公用底座：用半透明实体包围盒覆盖模型，可穿墙。
 * 只画盒子不注入实体渲染器，避免与 OptiFine 着色器冲突。
 */
public abstract class ChamsBase extends Module {

    protected NumberValue expand;
    protected BooleanValue throughWalls;
    protected BooleanValue players;
    protected BooleanValue mobs;
    protected BooleanValue animals;
    protected ColorValue color;

    protected ChamsBase(int rgb, double expandDefault, boolean throughWallsDefault) {
        this.color = new ColorValue("Color", this, new Color(rgb));
        this.expand = new NumberValue("Expand", this, expandDefault, 0.0, 1.0, 0.05);
        this.throughWalls = new BooleanValue("Through Walls", this, throughWallsDefault);
        this.players = new BooleanValue("Players", this, true);
        this.mobs = new BooleanValue("Mobs", this, false);
        this.animals = new BooleanValue("Animals", this, false);
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        if (this.throughWalls.wo()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 110));

        int drawn = 0;
        for (Entity entity : TargetComponent.renderCached(this.players.wo(), false, this.animals.wo(), this.mobs.wo(), false)) {
            if (drawn++ >= 64) {
                break;
            }
            if (entity == aEg.thePlayer || entity.isDead || Client.a.getBotManager().a(entity)) {
                continue;
            }
            double d = this.expand.wo().doubleValue();
            RenderUtil.drawBoundingBox(entity.getEntityBoundingBox().expand(d, d, d));
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}
