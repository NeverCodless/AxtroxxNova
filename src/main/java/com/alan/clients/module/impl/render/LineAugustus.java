package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

/**
 * Line，移植自 Augustus：
 * MoveLine 记录并绘制移动轨迹（按时间淡出）；AuraLine 可视化静默旋转——真实视角的朝向线
 * 与每 tick 的旋转采样点，方便检查 KillAura 的转法。
 * 参考的 Blur/Shadow 后处理没有对应基建，用逐顶点 alpha 淡化近似；
 * 每 tick 采样点画成 0.004 的实心小方块（与参考一致的尺寸）。
 */
@ModuleInfo(aliases = {"Line - Augustus"}, description = "移动轨迹与旋转可视化（移植自 Augustus）", category = Category.RENDER)
public final class LineAugustus extends Module {

    private final BooleanValue activateMoveLine = new BooleanValue("Activate Move Line", this, true);
    private final ColorValue moveLineColor = new ColorValue("Move Line Color", this, new Color(77, 0, 255, 255),
            () -> this.activateMoveLine.wo());
    private final NumberValue lineWidth = new NumberValue("Line Width", this, 2.0, 0.1, 4.0, 0.1,
            () -> this.activateMoveLine.wo());
    private final NumberValue lineTime = new NumberValue("Line Time", this, 3000.0, 500.0, 20000.0, 100.0,
            () -> this.activateMoveLine.wo());
    private final BooleanValue resetOnTeleport = new BooleanValue("Reset On Teleport", this, true,
            () -> this.activateMoveLine.wo());

    private final BooleanValue activateAuraLine = new BooleanValue("Activate Aura Line", this, true);
    private final BooleanValue displayLegitimate = new BooleanValue("Display Legit Rotations", this, true,
            () -> this.activateAuraLine.wo());
    private final BooleanValue atCurrentPosition = new BooleanValue("At Current Position", this, false,
            () -> this.activateAuraLine.wo());
    private final ColorValue auraColor = new ColorValue("Aura Color", this, new Color(255, 80, 80, 255),
            () -> this.activateAuraLine.wo());
    private final NumberValue auraWidth = new NumberValue("Aura Line Width", this, 1.5, 0.1, 4.0, 0.1,
            () -> this.activateAuraLine.wo());
    private final NumberValue auraLineTime = new NumberValue("Aura Line Time", this, 3000.0, 500.0, 20000.0, 100.0,
            () -> this.activateAuraLine.wo());
    private final BooleanValue resetOnTeleportAura = new BooleanValue("Reset Aura On Teleport", this, true,
            () -> this.activateAuraLine.wo());

    private final List<Sample> movePoints = new ArrayList<>();
    private final List<Sample> renderRotations = new ArrayList<>();
    private final List<Sample> tickRotations = new ArrayList<>();

    private static final class Sample {
        final double x;
        final double y;
        final double z;
        final long time;

        Sample(double x, double y, double z, long time) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.time = time;
        }
    }

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.activateMoveLine.wo()) {
            double x = aEg.thePlayer.lastTickPosX + (aEg.thePlayer.posX - aEg.thePlayer.lastTickPosX);
            double y = aEg.thePlayer.lastTickPosY + this.lineWidth.wo().doubleValue() / 100.0
                    + (aEg.thePlayer.posY - aEg.thePlayer.lastTickPosY);
            double z = aEg.thePlayer.lastTickPosZ + (aEg.thePlayer.posZ - aEg.thePlayer.lastTickPosZ);
            if (this.movePoints.isEmpty() || different(this.movePoints.get(this.movePoints.size() - 1), x, y, z)) {
                this.movePoints.add(new Sample(x, y, z, now));
            }
            long life = this.lineTime.wo().longValue();
            while (!this.movePoints.isEmpty() && now - this.movePoints.get(0).time > life) {
                this.movePoints.remove(0);
            }
        } else if (!this.movePoints.isEmpty()) {
            this.movePoints.clear();
        }

        if (this.activateAuraLine.wo()) {
            long life = this.auraLineTime.wo().longValue();
            Sample sample = this.rotationSample();
            if (sample != null) {
                this.tickRotations.add(sample);
            }
            while (!this.tickRotations.isEmpty() && now - this.tickRotations.get(0).time > life) {
                this.tickRotations.remove(0);
            }
        } else if (!this.tickRotations.isEmpty()) {
            this.tickRotations.clear();
        }
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (this.activateAuraLine.wo() && this.displayLegitimate.wo() && !this.hasKillAuraTarget()) {
            Sample sample = this.rotationSample();
            if (sample != null) {
                this.renderRotations.add(sample);
            }
            long life = this.auraLineTime.wo().longValue();
            while (!this.renderRotations.isEmpty() && now - this.renderRotations.get(0).time > life) {
                this.renderRotations.remove(0);
            }
        }

        GlStateManager.pushMatrix();
        try {
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            GL11.glEnable(2848);
            if (this.activateMoveLine.wo() && this.movePoints.size() > 1) {
                drawFadingLine(this.movePoints, this.moveLineColor.wo(), this.lineWidth.wo().floatValue(),
                        this.lineTime.wo().longValue(), now);
            }
            if (this.activateAuraLine.wo() && this.renderRotations.size() > 1) {
                drawFadingLine(this.renderRotations, this.auraColor.wo(), this.auraWidth.wo().floatValue(),
                        this.auraLineTime.wo().longValue(), now);
            }
            if (this.activateAuraLine.wo()) {
                drawTickPoints(this.tickRotations);
            }
            GL11.glDisable(2848);
            GlStateManager.enableTexture2D();
            GlStateManager.disableBlend();
            GlStateManager.enableDepth();
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        } finally {
            GlStateManager.popMatrix();
        }
    };

    private void drawFadingLine(List<Sample> samples, Color color, float width, long life, long now) {
        GL11.glLineWidth(width);
        GL11.glBegin(3);
        for (Sample s : samples) {
            float alpha = 1.0F - (float) (now - s.time) / (float) life;
            alpha = Math.max(0.0F, Math.min(1.0F, alpha));
            GL11.glColor4f(color.getRed() / 255.0F, color.getGreen() / 255.0F, color.getBlue() / 255.0F, alpha);
            GL11.glVertex3d(s.x - RenderManager.bUO, s.y - RenderManager.bUP, s.z - RenderManager.bUQ);
        }
        GL11.glEnd();
        GL11.glLineWidth(1.0F);
    }

    private void drawTickPoints(List<Sample> samples) {
        if (samples.isEmpty()) {
            return;
        }
        GL11.glColor4f(1.0F, 0.0F, 0.0F, 1.0F);
        double half = 0.002;
        GL11.glBegin(GL11.GL_QUADS);
        for (Sample s : samples) {
            double x = s.x - RenderManager.bUO;
            double y = s.y - RenderManager.bUP;
            double z = s.z - RenderManager.bUQ;
            cube(x, y, z, half);
        }
        GL11.glEnd();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void cube(double x, double y, double z, double h) {
        // 六个面，两个三角形拆成四边形以复用单一 QUADS 批次
        quad(x - h, y - h, z - h, x + h, y - h, z - h, x + h, y + h, z - h, x - h, y + h, z - h);
        quad(x - h, y - h, z + h, x + h, y - h, z + h, x + h, y + h, z + h, x - h, y + h, z + h);
        quad(x - h, y - h, z - h, x - h, y + h, z - h, x - h, y + h, z + h, x - h, y - h, z + h);
        quad(x + h, y - h, z - h, x + h, y + h, z - h, x + h, y + h, z + h, x + h, y - h, z + h);
        quad(x - h, y + h, z - h, x + h, y + h, z - h, x + h, y + h, z + h, x - h, y + h, z + h);
        quad(x - h, y - h, z - h, x + h, y - h, z - h, x + h, y - h, z + h, x - h, y - h, z + h);
    }

    private void quad(double x1, double y1, double z1, double x2, double y2, double z2,
                      double x3, double y3, double z3, double x4, double y4, double z4) {
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x2, y2, z2);
        GL11.glVertex3d(x3, y3, z3);
        GL11.glVertex3d(x4, y4, z4);
    }

    private Sample rotationSample() {
        float yaw = aEg.thePlayer.pl;
        float pitch = aEg.thePlayer.rotationPitch;
        // 与参考相同的朝向向量：yaw/pitch -> 单位方向
        float f = MathHelper.cos(-yaw * (float) (Math.PI / 180.0) - (float) Math.PI);
        float f2 = MathHelper.sin(-yaw * (float) (Math.PI / 180.0) - (float) Math.PI);
        float f3 = -MathHelper.cos(-pitch * (float) (Math.PI / 180.0));
        float f4 = MathHelper.sin(-pitch * (float) (Math.PI / 180.0));
        Vec3 eye = this.atCurrentPosition.wo()
                ? aEg.thePlayer.getPositionEyes(1.0F)
                : new Vec3(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        return new Sample(eye.xCoord + f2 * f3, eye.yCoord + f4, eye.zCoord + f * f3, System.currentTimeMillis());
    }

    private boolean hasKillAuraTarget() {
        KillAura aura = Client.a == null || Client.a.g() == null ? null : Client.a.g().c(KillAura.class);
        return aura != null && aura.isEnabled() && aura.jE != null;
    }

    private static boolean different(Sample last, double x, double y, double z) {
        return last.x != x || last.y != y || last.z != z;
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacket = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!(event.getPacket() instanceof S08PacketPlayerPosLook)) {
            return;
        }
        boolean clearMove = this.activateMoveLine.wo() && this.resetOnTeleport.wo();
        boolean clearAura = this.activateAuraLine.wo() && this.resetOnTeleportAura.wo();
        if (clearMove || clearAura) {
            // 包在 Netty 线程，清列表回主线程
            MainThreadUtil.run(() -> {
                if (clearMove) {
                    this.movePoints.clear();
                }
                if (clearAura) {
                    this.renderRotations.clear();
                    this.tickRotations.clear();
                }
            });
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.clearAll();

    private void clearAll() {
        this.movePoints.clear();
        this.renderRotations.clear();
        this.tickRotations.clear();
    }

    @Override
    public void onEnable() {
        this.clearAll();
    }

    @Override
    public void onDisable() {
        this.clearAll();
    }
}
