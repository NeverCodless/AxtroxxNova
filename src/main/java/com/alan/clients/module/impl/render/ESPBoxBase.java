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

/** 各客户端 ESP 方框的公共底座 */
public abstract class ESPBoxBase extends Module {

    protected final NumberValue expand = new NumberValue("Expand", this, 0.1, 0.0, 1.0, 0.05);
    protected final BooleanValue players = new BooleanValue("Players", this, true);
    protected final BooleanValue invisible = new BooleanValue("Invisibles", this, false);
    protected final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    protected final BooleanValue animals = new BooleanValue("Animals", this, false);

    protected ColorValue color;

    protected ESPBoxBase(int rgb) {
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glDepthMask(false);
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 90));

        int drawn = 0;
        for (Entity entity : TargetComponent.renderCached(this.players.wo(), this.invisible.wo(),
                this.animals.wo(), this.mobs.wo(), false)) {
            if (drawn++ >= 96) {
                break;
            }
            if (entity == aEg.thePlayer || entity.isDead || Client.a.getBotManager().a(entity)) {
                continue;
            }
            double d = this.expand.wo().doubleValue();
            // RenderUtil.drawBoundingBox 内部已减去 RenderManager 相机坐标，这里必须传世界坐标
            RenderUtil.drawBoundingBox(entity.getEntityBoundingBox().expand(d, d, d));
        }

        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GL11.glDepthMask(true);
        GlStateManager.popAttrib();
        GlStateManager.popMatrix();
    };
}
