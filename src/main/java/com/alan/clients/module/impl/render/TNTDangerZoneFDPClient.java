package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import org.lwjgl.opengl.GL11;

import java.awt.Color;

/**
 * TNTDangerZone，移植自 FDPClient 的 TNTESP 危险半径罩（只读逻辑，独立重写）：
 * 在每个已点燃 TNT 的位置画 8 格爆炸半径的水平圆盘/圆环，提示别站进去。
 * 与现有 TNTTimer（引信计时框）互补：本模块只表达「爆炸波及范围」。
 */
@ModuleInfo(aliases = {"TNTDangerZone - FDPClient"}, description = "TNT 爆炸半径警示圈（移植自 FDPClient）", category = Category.RENDER)
public final class TNTDangerZoneFDPClient extends Module {

    private final NumberValue radius = new NumberValue("Radius", this, 8.0, 4.0, 16.0, 0.5);
    private final NumberValue range = new NumberValue("Render Range", this, 48.0, 8.0, 128.0, 1.0);
    private final BooleanValue filled = new BooleanValue("Filled", this, false);
    private final ColorValue color = new ColorValue("Color", this, new Color(255, 80, 60, 190));

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double maxSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        double r = this.radius.wo().doubleValue();
        Color c = this.color.wo();
        double camX = RenderManager.bUO;
        double camY = RenderManager.bUP;
        double camZ = RenderManager.bUQ;

        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityTNTPrimed) || entity.getDistanceSqToEntity(aEg.thePlayer) > maxSq) {
                continue;
            }
            EntityTNTPrimed tnt = (EntityTNTPrimed) entity;
            double cx = tnt.posX - camX;
            double cy = tnt.posY + 0.05 - camY;
            double cz = tnt.posZ - camZ;

            GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT | GL11.GL_LINE_BIT);
            GL11.glPushMatrix();
            try {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDisable(GL11.GL_DEPTH_TEST);

                if (this.filled.wo()) {
                    GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, 0.22F);
                    GL11.glBegin(GL11.GL_TRIANGLE_FAN);
                    GL11.glVertex3d(cx, cy, cz);
                    for (int i = 0; i <= 360; i += 6) {
                        double a = Math.toRadians(i);
                        GL11.glVertex3d(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r);
                    }
                    GL11.glEnd();
                }

                GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, c.getAlpha() / 255.0F);
                GL11.glLineWidth(2.0F);
                GL11.glBegin(GL11.GL_LINE_LOOP);
                for (int i = 0; i <= 360; i += 6) {
                    double a = Math.toRadians(i);
                    GL11.glVertex3d(cx + Math.cos(a) * r, cy, cz + Math.sin(a) * r);
                }
                GL11.glEnd();
            } finally {
                GL11.glPopMatrix();
                GL11.glPopAttrib();
            }
        }
    };
}