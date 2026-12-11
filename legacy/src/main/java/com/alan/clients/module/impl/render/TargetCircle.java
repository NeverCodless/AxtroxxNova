package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

/**
 * TargetCircle：在 KillAura 当前目标脚下画圆环。
 */
@ModuleInfo(aliases = {"TargetCircle"}, description = "目标脚下圆环", category = Category.RENDER)
public final class TargetCircle extends Module {
    private final NumberValue radius = new NumberValue("Radius", this, 0.65, 0.2, 3.0, 0.05);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, true);
    private final ColorValue color = new ColorValue("Color", this, new Color(124, 156, 255, 180));
    private KillAura killAura;
    private static final double[] CIRCLE_COS = new double[64];
    private static final double[] CIRCLE_SIN = new double[64];

    static {
        for (int i = 0; i < 64; i++) {
            double angle = Math.PI * 2.0 * i / 64.0;
            CIRCLE_COS[i] = Math.cos(angle);
            CIRCLE_SIN[i] = Math.sin(angle);
        }
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.killAura == null) {
            this.killAura = Client.a.g().c(KillAura.class);
        }
        EntityLivingBase target = this.killAura == null ? null : this.killAura.jE;
        if (target == null || target.isDead || target.getHealth() <= 0.0F || target.worldObj != aEg.theWorld) {
            return;
        }
        double x = target.lastTickPosX + (target.posX - target.lastTickPosX) * event.getPartialTicks() - RenderManager.bUO;
        double y = target.lastTickPosY + (target.posY - target.lastTickPosY) * event.getPartialTicks() - RenderManager.bUP + 0.03;
        double z = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * event.getPartialTicks() - RenderManager.bUQ;
        double r = this.radius.wo().doubleValue();

        GlStateManager.pushMatrix();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GlStateManager.depthMask(false);
        if (this.throughWalls.wo()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        ColorUtil.glColor(this.color.wo());
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < 64; i++) {
            GL11.glVertex3d(x + CIRCLE_COS[i] * r, y, z + CIRCLE_SIN[i] * r);
        }
        GL11.glEnd();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.depthMask(true);
        GlStateManager.enableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };
}