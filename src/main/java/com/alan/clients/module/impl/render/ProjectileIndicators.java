package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

/** Slinky 风格来袭弹射物方向提示，只读世界并绘制 HUD。 */
@ModuleInfo(aliases = {"ProjectileIndicators"}, description = "来袭弹射物方向指示（Slinky 参考）", category = Category.RENDER)
public final class ProjectileIndicators extends Module {
    private static final int MAX_INDICATORS = 10;
    private final Indicator[] indicators = new Indicator[MAX_INDICATORS];
    private final BooleanValue arrows = new BooleanValue("Arrows", this, true);
    private final BooleanValue fireballs = new BooleanValue("Fireballs", this, true);
    private final BooleanValue enderPearls = new BooleanValue("Ender Pearls", this, true);
    private final BooleanValue onlyApproaching = new BooleanValue("Only Approaching", this, true);
    private final NumberValue radius = new NumberValue("Radius", this, 38.0, 18.0, 80.0, 1.0);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.5, 0.1);
    private final NumberValue range = new NumberValue("Range", this, 64.0, 8.0, 128.0, 1.0);
    private int count;

    public ProjectileIndicators() {
        for (int i = 0; i < indicators.length; ++i) {
            indicators[i] = new Indicator();
        }
    }

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        this.count = 0;
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double px = aEg.thePlayer.posX;
        double py = aEg.thePlayer.posY;
        double pz = aEg.thePlayer.posZ;
        double maxRangeSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (this.count >= MAX_INDICATORS) {
                break;
            }
            int kind;
            if (entity instanceof EntityArrow && this.arrows.wo()) {
                if (Math.abs(((EntityArrow) (entity)).motionX) + Math.abs(((EntityArrow) (entity)).motionY) + Math.abs(((EntityArrow) (entity)).motionZ) < 0.05) {
                    continue;
                }
                kind = 0;
            } else if (entity instanceof EntityFireball && this.fireballs.wo()) {
                kind = 1;
            } else if (entity instanceof EntityEnderPearl && this.enderPearls.wo()) {
                kind = 2;
            } else {
                continue;
            }
            double dx = entity.posX - px;
            double dy = entity.posY - py;
            double dz = entity.posZ - pz;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq > maxRangeSq) {
                continue;
            }
            if (this.onlyApproaching.wo()) {
                double relativeX = (entity.posX - entity.lastTickPosX) - (aEg.thePlayer.posX - aEg.thePlayer.lastTickPosX);
                double relativeY = (entity.posY - entity.lastTickPosY) - (aEg.thePlayer.posY - aEg.thePlayer.lastTickPosY);
                double relativeZ = (entity.posZ - entity.lastTickPosZ) - (aEg.thePlayer.posZ - aEg.thePlayer.lastTickPosZ);
                if (dx * relativeX + dy * relativeY + dz * relativeZ >= 0.0) {
                    continue;
                }
            }
            Indicator indicator = this.indicators[this.count++];
            indicator.x = entity.posX;
            indicator.y = entity.posY;
            indicator.z = entity.posZ;
            indicator.previousX = entity.lastTickPosX;
            indicator.previousY = entity.lastTickPosY;
            indicator.previousZ = entity.lastTickPosZ;
            indicator.kind = kind;
            indicator.distance = Math.sqrt(distanceSq);
            indicator.label = Math.round(indicator.distance) + "m";
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (this.count == 0 || aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings.hideGUI || aEg.currentScreen != null) {
            return;
        }
        float centerX = event.getScaledResolution().getScaledWidth() / 2.0F;
        float centerY = event.getScaledResolution().getScaledHeight() / 2.0F;
        float drawRadius = this.radius.wo().floatValue();
        float drawScale = this.scale.wo().floatValue();
        float partialTicks = event.getPartialTicks();
        double pulse = Math.sin(System.currentTimeMillis() / 90.0) * 0.15 + 0.85;

        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.disableLighting();
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glLineWidth(1.0F);
        try {
            for (int i = 0; i < this.count; ++i) {
                Indicator indicator = this.indicators[i];
                double x = indicator.previousX + (indicator.x - indicator.previousX) * partialTicks;
                double y = indicator.previousY + (indicator.y - indicator.previousY) * partialTicks;
                double z = indicator.previousZ + (indicator.z - indicator.previousZ) * partialTicks;
                float yaw = (float)(Math.toDegrees(Math.atan2(z - aEg.thePlayer.posZ, x - aEg.thePlayer.posX)) - 90.0);
                float angle = MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl);
                int rgb = indicator.distance < 15.0 ? 0xFF5555 : indicator.distance < 30.0 ? 0xFFD555 : 0xFFFFFF;
                if (indicator.kind == 1) rgb = 0xFF8844;
                if (indicator.kind == 2) rgb = 0x88FFCC;
                int color = (rgb & 0xFFFFFF) | ((int)(255.0 * pulse) << 24);

                GL11.glPushMatrix();
                GL11.glTranslated(centerX, centerY, 0.0);
                GL11.glRotatef(angle, 0.0F, 0.0F, 1.0F);
                GL11.glTranslated(0.0, -drawRadius, 0.0);
                GL11.glScaled(drawScale, drawScale, 1.0);
                RenderUtil.f(((color >> 16) & 0xFF) / 255.0F, ((color >> 8) & 0xFF) / 255.0F,
                        (color & 0xFF) / 255.0F, ((color >>> 24) & 0xFF) / 255.0F);
                GL11.glBegin(GL11.GL_TRIANGLES);
                GL11.glVertex2d(0.0, -6.0);
                GL11.glVertex2d(-4.5, 4.0);
                GL11.glVertex2d(4.5, 4.0);
                GL11.glEnd();
                GL11.glPopMatrix();

                GlStateManager.enableTexture2D();
                GL11.glPushMatrix();
                GL11.glTranslated(centerX, centerY, 0.0);
                GL11.glRotatef(angle, 0.0F, 0.0F, 1.0F);
                GL11.glTranslated(0.0, -drawRadius - 10.0F * drawScale, 0.0);
                GL11.glRotatef(-angle, 0.0F, 0.0F, 1.0F);
                GL11.glScaled(drawScale, drawScale, 1.0);
                float labelWidth = aEg.fontRendererObj.getStringWidth(indicator.label);
                aEg.fontRendererObj.b(indicator.label, -labelWidth / 2.0F, 0.0F, color);
                GL11.glPopMatrix();
                GlStateManager.disableTexture2D();
            }
        } finally {
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GlStateManager.enableLighting();
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.count = 0;

    @Override
    public void onDisable() {
        this.count = 0;
    }

    private static final class Indicator {
        private double x;
        private double y;
        private double z;
        private double previousX;
        private double previousY;
        private double previousZ;
        private double distance;
        private int kind;
        private String label = "";
    }
}
