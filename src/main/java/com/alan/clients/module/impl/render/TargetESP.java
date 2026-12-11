package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

/**
 * TargetESP，移植自 NightX：
 * 记录被攻击过的实体，在目标脚下画双色圆环，6 秒内没再攻击或目标死亡/超出范围就移除。
 * NightX 原版是永久保留直到死亡或离开 6 格，这里加了范围值，避免远距离目标一直画。
 */
@ModuleInfo(aliases = {"TargetESP"}, description = "攻击目标脚下圆环（移植自 NightX）", category = Category.RENDER)
public final class TargetESP extends Module {

    private static final int SEGMENTS = 12;
    private static final double RADIUS = 0.8;

    private final NumberValue range = new NumberValue("Range", this, 6.0, 3.0, 12.0, 1.0);
    private final List<EntityLivingBase> targets = new ArrayList<>();

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        EntityLivingBase target = event.getLiving();
        if (target == null || target == aEg.thePlayer || target.isDead) {
            return;
        }
        if (Client.a.getBotManager().a(target) || this.targets.contains(target)) {
            return;
        }
        this.targets.add(target);
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI || this.targets.isEmpty()) {
            return;
        }
        double max = this.range.wo().doubleValue();
        float partial = event.getPartialTicks();
        GlStateManager.pushMatrix();
        GlStateManager.loadIdentity();
        aEg.entityRenderer.orientCamera(aEg.timer.bWm);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        Iterator<EntityLivingBase> iterator = this.targets.iterator();
        while (iterator.hasNext()) {
            EntityLivingBase target = iterator.next();
            // 死亡、换世界、超出范围的目标不再绘制，避免列表无限增长
            if (target == null || target.isDead || target.worldObj != aEg.theWorld
                    || aEg.thePlayer.getDistanceToEntity(target) > max) {
                iterator.remove();
                continue;
            }
            double x = target.lastTickPosX + (target.posX - target.lastTickPosX) * partial;
            double y = target.lastTickPosY + (target.posY - target.lastTickPosY) * partial + 0.02;
            double z = target.lastTickPosZ + (target.posZ - target.lastTickPosZ) * partial;
            this.drawRings(x, y, z);
        }

        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GlStateManager.popMatrix();
        GlStateManager.resetColor();
    };

    /** 一次批量画完黑白两圈，避免每段都走一次 drawLine 的状态切换。 */
    private void drawRings(double x, double y, double z) {
        GL11.glPushMatrix();
        // 世界坐标减去相机位置，和 RenderUtil.drawLine 的坐标系一致
        GL11.glTranslated(x - RenderManager.bUO, y - RenderManager.bUP, z - RenderManager.bUQ);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);

        GL11.glLineWidth(4.6F);
        GL11.glColor4f(0.0F, 0.0F, 0.0F, 200.0F / 255.0F);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = Math.PI * 2.0 * i / SEGMENTS;
            GL11.glVertex3d(Math.cos(angle) * RADIUS, 0.0, Math.sin(angle) * RADIUS);
        }
        GL11.glEnd();

        GL11.glLineWidth(3.0F);
        GL11.glColor4f(1.0F, 140.0F / 255.0F, 1.0F, 220.0F / 255.0F);
        GL11.glBegin(GL11.GL_LINE_LOOP);
        for (int i = 0; i < SEGMENTS; i++) {
            double angle = Math.PI * 2.0 * i / SEGMENTS;
            GL11.glVertex3d(Math.cos(angle) * RADIUS, 0.0, Math.sin(angle) * RADIUS);
        }
        GL11.glEnd();

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        GL11.glPopMatrix();
    }

    @Override
    public void onDisable() {
        this.targets.clear();
    }
}
