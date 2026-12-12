package com.alan.clients.module.impl.other;

import com.alan.clients.component.impl.render.ProjectionComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderEye;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

import javax.vecmath.Vector4d;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * StrongholdFinder，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 记录末影之眼的抛出方向，两次方向夹角足够时用直线交点三角定位要塞，
 * 画方向射线与预测框并播报坐标。纯数学 + 实体扫描，无 Mixin。
 */
@ModuleInfo(aliases = {"StrongholdFinder - FDPClient"}, description = "末影之眼三角定位要塞（移植自 FDPClient）", category = Category.PLAYER)
public final class StrongholdFinderFDPClient extends Module {

    private static final double RAY_LENGTH = 2048.0;

    private final ColorValue color = new ColorValue("Color", this, new Color(0, 200, 255));
    private final NumberValue minAngleDifference = new NumberValue("Min Angle Difference", this, 2.0, 0.5, 20.0, 0.5);
    private final BooleanValue renderRays = new BooleanValue("Render Rays", this, false);
    private final BooleanValue renderTopChunks = new BooleanValue("Render Top Chunks", this, true);
    private final BooleanValue resetOnWorldChange = new BooleanValue("Reset On World Change", this, true);
    private final BooleanValue announcePrediction = new BooleanValue("Announce Prediction", this, true);

    private final Set<Integer> knownEyes = new HashSet<>();
    private final List<EyeThrow> throwsList = new ArrayList<>();
    private EyeThrow prevThrow;
    private EyeThrow lastThrow;
    private Double resultX;
    private Double resultZ;
    private int scanTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.scanTicks++ % 2 != 0) {
            return;
        }
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityEnderEye) || !this.knownEyes.add(((EntityEnderEye) (entity)).getEntityId())) {
                continue;
            }
            double dx = ((EntityEnderEye) (entity)).motionX;
            double dz = ((EntityEnderEye) (entity)).motionZ;
            if (Math.sqrt(dx * dx + dz * dz) < 1.0E-4) {
                continue;
            }
            this.prevThrow = this.lastThrow;
            this.lastThrow = new EyeThrow(((EntityEnderEye) (entity)).posX, ((EntityEnderEye) (entity)).posZ, dx, dz);
            this.throwsList.add(this.lastThrow);
            if (this.throwsList.size() > 64) {
                this.throwsList.remove(0);
            }
            this.triangulate();
        }
    };

    private void triangulate() {
        EyeThrow a = this.prevThrow;
        EyeThrow b = this.lastThrow;
        if (a == null || b == null) {
            return;
        }
        double rawDiff = Math.toDegrees(Math.atan2(a.dz, a.dx) - Math.atan2(b.dz, b.dx));
        double angleDiff = Math.abs(((rawDiff + 540.0) % 360.0) - 180.0);
        if (angleDiff < this.minAngleDifference.wo().doubleValue()) {
            ChatUtil.b("§e[StrongholdFinder] §7Throw directions too similar (%.1f°). Move to the side and throw another eye.", angleDiff);
            return;
        }
        double denom = a.dx * b.dz - a.dz * b.dx;
        if (Math.abs(denom) < 1.0E-6) {
            return;
        }
        double t = ((b.x - a.x) * b.dz - (b.z - a.z) * b.dx) / denom;
        double x = a.x + t * a.dx;
        double z = a.z + t * a.dz;
        this.resultX = x;
        this.resultZ = z;
        if (this.announcePrediction.wo()) {
            int distance = (int) Math.sqrt((x - aEg.thePlayer.posX) * (x - aEg.thePlayer.posX)
                    + (z - aEg.thePlayer.posZ) * (z - aEg.thePlayer.posZ));
            ChatUtil.b("§b[StrongholdFinder] §aStronghold at X §f%d §aZ §f%d §7(~%dm)", (int) x, (int) z, distance);
        }
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        Color c = this.color.wo();
        if (this.renderRays.wo() && !this.throwsList.isEmpty()) {
            double camX = RenderManager.bUO;
            double camY = RenderManager.bUP;
            double camZ = RenderManager.bUQ;
            double y = aEg.thePlayer.posY - camY;
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_LINE_SMOOTH);
            GL11.glLineWidth(1.5F);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(false);
            GL11.glBegin(GL11.GL_LINES);
            GL11.glColor4f(c.getRed() / 255.0F, c.getGreen() / 255.0F, c.getBlue() / 255.0F, 170.0F / 255.0F);
            for (EyeThrow t : this.throwsList) {
                double len = Math.sqrt(t.dx * t.dx + t.dz * t.dz);
                if (len < 1.0E-6) {
                    continue;
                }
                double nx = t.dx / len;
                double nz = t.dz / len;
                double sx = t.x - camX;
                double sz = t.z - camZ;
                GL11.glVertex3d(sx, y, sz);
                GL11.glVertex3d(sx + nx * RAY_LENGTH, y, sz + nz * RAY_LENGTH);
            }
            GL11.glEnd();
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LINE_SMOOTH);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
        }
        if (this.resultX == null || this.resultZ == null || !this.renderTopChunks.wo()) {
            return;
        }
        RenderUtil.color(c);
        double baseY = aEg.thePlayer.posY - 2.0;
        double topY = aEg.thePlayer.posY + 60.0;
        RenderUtil.drawBoundingBox(new AxisAlignedBB(
                this.resultX - 0.5, baseY, this.resultZ - 0.5,
                this.resultX + 0.5, topY, this.resultZ + 0.5));
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || this.resultX == null || this.resultZ == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        Vector4d screen = ProjectionComponent.point(this.resultX, aEg.thePlayer.posY + 2.0, this.resultZ);
        if (screen == null) {
            return;
        }
        int distance = (int) Math.sqrt((this.resultX - aEg.thePlayer.posX) * (this.resultX - aEg.thePlayer.posX)
                + (this.resultZ - aEg.thePlayer.posZ) * (this.resultZ - aEg.thePlayer.posZ));
        String text = "Stronghold [" + distance + "m]";
        float x = (float) screen.x - aEg.fontRendererObj.getStringWidth(text) / 2.0F;
        aEg.fontRendererObj.b(text, x, (float) screen.y, this.color.wo().getRGB());
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 实体 ID 跨世界会复用，knownEyes 必须无条件清，否则新末影之眼被当「已知」跳过
        this.knownEyes.clear();
        if (this.resetOnWorldChange.wo()) {
            this.reset();
        }
    };

    private void reset() {
        this.knownEyes.clear();
        this.throwsList.clear();
        this.prevThrow = null;
        this.lastThrow = null;
        this.resultX = null;
        this.resultZ = null;
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
    }

    private static final class EyeThrow {
        private final double x;
        private final double z;
        private final double dx;
        private final double dz;

        private EyeThrow(double x, double z, double dx, double dz) {
            this.x = x;
            this.z = z;
            this.dx = dx;
            this.dz = dz;
        }
    }
}