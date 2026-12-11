package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

/**
 * ChinaHat，移植自 Exhibition：
 * 在玩家头顶画一圈彩色圆锥帽，可以只画 KillAura 当前目标。
 * 纯 GL 几何，不依赖材质；第一人称下不画自己。
 */
@ModuleInfo(aliases = {"ChinaHat - Exhibition"}, description = "头顶彩色圆环帽（移植自 Exhibition）", category = Category.RENDER)
public final class ChinaHatExhibition extends Module {

    private final NumberValue size = new NumberValue("Size", this, 0.5, 0.2, 1.5, 0.1);
    private final NumberValue points = new NumberValue("Points", this, 30.0, 8.0, 90.0, 1.0);
    private final BooleanValue targetOnly = new BooleanValue("Target Only", this, true);

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        float partial = event.getPartialTicks();
        // 彩虹色一帧只算一次，所有玩家共用
        float hue = (System.currentTimeMillis() % 3000L) / 3000.0F;
        Color color = Color.getHSBColor(hue, 0.65F, 1.0F);
        if (this.targetOnly.wo()) {
            KillAura aura = this.e(KillAura.class);
            if (aura == null || !aura.isEnabled() || aura.jE == null || aura.jE.isDead) {
                return;
            }
            this.drawHat(aura.jE, partial, color);
            return;
        }
        for (EntityLivingBase player : aEg.theWorld.playerEntities) {
            if (player.isDead || (player == aEg.thePlayer && aEg.gameSettings.thirdPersonView == 0)) {
                continue;
            }
            this.drawHat(player, partial, color);
        }
    };

    private void drawHat(EntityLivingBase player, float partial, Color color) {
        double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * partial;
        double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * partial + player.height + 0.12;
        double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partial;
        double radius = this.size.wo().doubleValue();
        int segments = this.points.wo().intValue();
        double coneHeight = radius * 0.9;

        GL11.glPushMatrix();
        // 世界坐标减相机位置，和 RenderUtil 的坐标系一致
        GL11.glTranslated(x - RenderManager.bUO, y - RenderManager.bUP, z - RenderManager.bUQ);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDepthMask(false);
        GL11.glColor4f(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, 0.75F);

        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glVertex3d(0.0, coneHeight, 0.0);
        for (int i = 0; i <= segments; i++) {
            double angle = Math.PI * 2.0 * i / segments;
            GL11.glVertex3d(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
        }
        GL11.glEnd();

        GL11.glLineWidth(1.5F);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 0.6F);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < segments; i++) {
            double angle = Math.PI * 2.0 * i / segments;
            GL11.glVertex3d(Math.cos(angle) * radius, 0.0, Math.sin(angle) * radius);
        }
        GL11.glEnd();

        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
        GlStateManager.resetColor();
    }
}
