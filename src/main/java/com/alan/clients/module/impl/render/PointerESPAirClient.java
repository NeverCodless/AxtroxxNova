package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.component.impl.combat.TargetComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.List;

/**
 * PointerESP，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 在屏幕中心周围画箭头，指向视野外的敌人（2D 屏幕箭头 / 3D 地面箭头），
 * 按血量配色、按距离衰减透明度。实体列表复用 TargetComponent 的渲染缓存，避免每帧全量扫描。
 */
@ModuleInfo(aliases = {"PointerESP - AirClient"}, description = "视野外敌人箭头指示（移植自 AirClient）", category = Category.RENDER)
public final class PointerESPAirClient extends Module {

    private final ModeValue dimension = new ModeValue("Dimension", this)
            .add(new SubMode("2d")).add(new SubMode("3d")).setDefault("2d");
    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Solid")).add(new SubMode("Line")).add(new SubMode("LoopLine")).setDefault("Solid");
    private final NumberValue thickness = new NumberValue("Thickness", this, 3.0, 1.0, 5.0, 0.5);
    private final ColorValue color = new ColorValue("Color", this, new Color(255, 111, 255));
    private final ModeValue healthMode = new ModeValue("Health Mode", this)
            .add(new SubMode("None")).add(new SubMode("Custom")).setDefault("Custom");
    private final ColorValue healthColor = new ColorValue("Health Color", this, new Color(255, 255, 0));
    private final BooleanValue absorption = new BooleanValue("Absorption", this, true);
    private final BooleanValue distanceAlpha = new BooleanValue("Distance Alpha", this, true);
    private final NumberValue alphaMin = new NumberValue("Alpha Min", this, 100.0, -50.0, 255.0, 1.0);
    private final NumberValue maxRenderDistance = new NumberValue("Max Render Distance", this, 50.0, 1.0, 200.0, 1.0);
    private final NumberValue arrowSize = new NumberValue("Arrow Size", this, 10.0, 1.0, 30.0, 1.0);
    private final NumberValue arrowAngle = new NumberValue("Arrow Angle", this, 50.0, 10.0, 90.0, 1.0);
    private final NumberValue arrowRadius = new NumberValue("Arrow Radius", this, 50.0, 10.0, 100.0, 1.0);

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !"2d".equals(this.dimension.wo().getName())) {
            return;
        }
        ScaledResolution resolution = event.getScaledResolution();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(resolution.getScaledWidth() / 2.0F, resolution.getScaledHeight() / 2.0F, 0.0F);
            this.draw(aEg.timer.bWm);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !"3d".equals(this.dimension.wo().getName())) {
            return;
        }
        // pushAttrib 保存全部 GL 状态，popAttrib 统一还原，避免硬编码假设先前状态
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(1.0F, -1000000.0F);
            GL11.glScaled(0.01, 0.01, 0.01);
            GL11.glRotatef(90.0F, 1.0F, 0.0F, 0.0F);
            GL11.glRotatef(180.0F + aEg.thePlayer.pl, 0.0F, 0.0F, 1.0F);
            this.draw(event.getPartialTicks());
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    };

    private void draw(float ticks) {
        List<EntityLivingBase> entities = TargetComponent.renderCached(true, true, true, true, false);
        if (entities.isEmpty()) {
            return;
        }
        double maxDist = this.maxRenderDistance.wo().doubleValue();
        double maxDistSq = maxDist * maxDist;
        float radius = -this.arrowRadius.wo().floatValue();
        float size = this.arrowSize.wo().floatValue();
        int halfAngle = this.arrowAngle.wo().intValue() / 2;
        String drawMode = this.mode.wo().getName();
        boolean healthCustom = "Custom".equals(this.healthMode.wo().getName());
        Color base = this.color.wo();
        Color health = this.healthColor.wo();

        double playerX = aEg.thePlayer.lastTickPosX + (aEg.thePlayer.posX - aEg.thePlayer.lastTickPosX) * ticks;
        double playerZ = aEg.thePlayer.lastTickPosZ + (aEg.thePlayer.posZ - aEg.thePlayer.lastTickPosZ) * ticks;
        double yawRad = aEg.thePlayer.pl * (Math.PI / 180.0);
        double cos = Math.cos(yawRad);
        double sin = Math.sin(yawRad);

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        for (EntityLivingBase entity : entities) {
            if (entity.isDead || aEg.thePlayer.getDistanceSqToEntity(entity) > maxDistSq) {
                continue;
            }
            double ex = entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * ticks;
            double ez = entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * ticks;
            double pos1 = (ex - playerX) * 0.2;
            double pos2 = (ez - playerZ) * 0.2;
            double rotY = -(pos2 * cos - pos1 * sin);
            double rotX = -(pos1 * cos + pos2 * sin);
            float angle = (float) (Math.atan2(rotY, rotX) * 180.0 / Math.PI) + 90.0F;

            int alpha = base.getAlpha();
            if (this.distanceAlpha.wo()) {
                double dist = Math.sqrt((playerX - ex) * (playerX - ex) + (playerZ - ez) * (playerZ - ez));
                double ratio = Math.min(1.0, dist / maxDist);
                alpha = (int) (alpha - ratio * (alpha - this.alphaMin.wo().intValue()));
                alpha = Math.max(0, Math.min(255, alpha));
            }
            Color arrowColor;
            if (healthCustom) {
                float maxHealth = Math.max(1.0F, entity.getMaxHealth());
                float hp = entity.getHealth() + (this.absorption.wo() ? entity.getAbsorptionAmount() : 0.0F);
                float fraction = Math.max(0.0F, Math.min(1.0F, hp / maxHealth));
                arrowColor = new Color(
                        (int) (255 + (health.getRed() - 255) * fraction),
                        (int) (0 + (health.getGreen() - 0) * fraction),
                        (int) (0 + (health.getBlue() - 0) * fraction),
                        alpha);
            } else {
                arrowColor = new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
            }
            GL11.glColor4f(arrowColor.getRed() / 255.0F, arrowColor.getGreen() / 255.0F,
                    arrowColor.getBlue() / 255.0F, arrowColor.getAlpha() / 255.0F);
            GL11.glRotatef(angle, 0.0F, 0.0F, 1.0F);

            double ax = Math.sin(-halfAngle * Math.PI / 180.0) * size;
            double ay = radius + Math.cos(-halfAngle * Math.PI / 180.0) * size;
            double bx = Math.sin(halfAngle * Math.PI / 180.0) * size;
            double by = radius + Math.cos(halfAngle * Math.PI / 180.0) * size;
            if ("Solid".equals(drawMode)) {
                GL11.glBegin(GL11.GL_TRIANGLES);
                GL11.glVertex2f(0.0F, radius);
                GL11.glVertex2d(ax, ay);
                GL11.glVertex2d(bx, by);
                GL11.glEnd();
            } else {
                GL11.glLineWidth(this.thickness.wo().floatValue());
                GL11.glBegin(GL11.GL_LINE_STRIP);
                GL11.glVertex2d(ax, ay);
                GL11.glVertex2f(0.0F, radius);
                GL11.glVertex2d(bx, by);
                if ("LoopLine".equals(drawMode)) {
                    GL11.glVertex2d(ax, ay);
                }
                GL11.glEnd();
            }
            GL11.glRotatef(-angle, 0.0F, 0.0F, 1.0F);
        }
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}