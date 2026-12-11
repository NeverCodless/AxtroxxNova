package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.movement.Flight;
import com.alan.clients.module.impl.movement.LongJump;
import com.alan.clients.module.impl.movement.Speed;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.motion.StrafeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

/**
 * TargetStrafe，移植自 LeaderClient：
 * 在目标周围按 Points 数切一圈候选点，选离自己最近点的相邻点作为下一步绕行方向；
 * 撞墙或候选点落水就反向。Strafe 阶段把输入改成纯前进并按 targetYaw 移动。
 * 与 movement 分类的 Rise 版 TargetStrafe（±135° 固定绕位）算法不同。
 */
@ModuleInfo(aliases = {"TargetStrafe - LeaderClient"}, description = "圆周选点绕行（移植自 LeaderClient）", category = Category.COMBAT)
public final class TargetStrafeLeaderClient extends Module {

    private final NumberValue radius = new NumberValue("Radius", this, 1.0, 0.0, 6.0, 0.1);
    private final NumberValue points = new NumberValue("Points", this, 6.0, 3.0, 24.0, 1.0);
    private final BooleanValue requirePress = new BooleanValue("Require Press", this, true);
    private final BooleanValue speedOnly = new BooleanValue("Speed Only", this, true);
    private final ModeValue showTarget = new ModeValue("Show Target", this)
            .add(new SubMode("None")).add(new SubMode("Default")).setDefault("Default");

    private EntityLivingBase target;
    private float targetYaw = Float.NaN;
    private int direction = 1;
    // 3..24 个点的单位圆预先算好，避免每 tick/每帧重复 sin/cos
    private static final float[][] CIRCLE_COS = new float[25][25];
    private static final float[][] CIRCLE_SIN = new float[25][25];

    static {
        for (int count = 3; count <= 24; count++) {
            for (int i = 0; i < count; i++) {
                double angle = i * Math.PI * 2.0 / count;
                CIRCLE_COS[count][i] = (float)Math.cos(angle);
                CIRCLE_SIN[count][i] = (float)Math.sin(angle);
            }
        }
    }

    private boolean canStrafe() {
        if (this.speedOnly.wo()) {
            Speed speed = this.e(Speed.class);
            Flight flight = this.e(Flight.class);
            LongJump longJump = this.e(LongJump.class);
            if (speed == null || !speed.isEnabled()) {
                if (flight == null || !flight.isEnabled()) {
                    if (longJump == null || !longJump.isEnabled()) {
                        return false;
                    }
                }
            }
        }
        return !this.requirePress.wo() || aEg.gameSettings.keyBindJump.isKeyDown();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        boolean left = aEg.gameSettings.keyBindLeft.isKeyDown();
        boolean right = aEg.gameSettings.keyBindRight.isKeyDown();
        if (left ^ right) {
            this.direction = left ? 1 : -1;
        }
        KillAura aura = this.e(KillAura.class);
        this.target = this.canStrafe() && aura != null && aura.isEnabled() ? aura.jE : null;
        if (this.target == null || this.target.isDead) {
            this.targetYaw = Float.NaN;
            return;
        }
        int count = this.points.wo().intValue();
        double r = this.radius.wo().doubleValue();
        double closestDistance = Double.MAX_VALUE;
        int closestIndex = -1;
        for (int i = 0; i < count; i++) {
            double px = this.target.posX + r * CIRCLE_COS[count][i];
            double pz = this.target.posZ + r * CIRCLE_SIN[count][i];
            double distance = aEg.thePlayer.getDistanceSq(px, aEg.thePlayer.posY, pz);
            if (distance < closestDistance) {
                closestDistance = distance;
                closestIndex = i;
            }
        }
        if (aEg.thePlayer.isCollidedHorizontally) {
            this.direction *= -1;
        }
        int nextIndex = Math.floorMod(closestIndex + this.direction, count);
        if (this.inWater(this.target.posX + r * CIRCLE_COS[count][nextIndex],
                this.target.posZ + r * CIRCLE_SIN[count][nextIndex])) {
            this.direction *= -1;
            nextIndex = Math.floorMod(closestIndex + this.direction, count);
        }
        double nextX = this.target.posX + r * CIRCLE_COS[count][nextIndex];
        double nextZ = this.target.posZ + r * CIRCLE_SIN[count][nextIndex];
        this.targetYaw = (float)Math.toDegrees(Math.atan2(nextZ - aEg.thePlayer.posZ, nextX - aEg.thePlayer.posX)) - 90.0F;
    };

    private boolean inWater(double x, double z) {
        AxisAlignedBB box = new AxisAlignedBB(x - 0.015, aEg.thePlayer.posY, z - 0.015,
                x + 0.015, aEg.thePlayer.posY + aEg.thePlayer.height, z + 0.015);
        return aEg.theWorld.isMaterialInBB(box, Material.water);
    }

    @EventLink
    public final Listener<StrafeEvent> onStrafe = event -> {
        if (aEg.thePlayer == null || Float.isNaN(this.targetYaw)
                || !aEg.gameSettings.keyBindForward.isKeyDown()) {
            return;
        }
        event.setStrafe(0.0F);
        event.setForward(1.0F);
        event.setYaw(this.targetYaw);
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || this.target == null || "None".equals(this.showTarget.wo().getName())) {
            return;
        }
        double x = this.target.lastTickPosX + (this.target.posX - this.target.lastTickPosX) * event.getPartialTicks() - aEg.getRenderManager().viewerPosX;
        double y = this.target.lastTickPosY + (this.target.posY - this.target.lastTickPosY) * event.getPartialTicks() - aEg.getRenderManager().viewerPosY;
        double z = this.target.lastTickPosZ + (this.target.posZ - this.target.lastTickPosZ) * event.getPartialTicks() - aEg.getRenderManager().viewerPosZ;
        double r = this.radius.wo().doubleValue();
        int count = this.points.wo().intValue();
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GL11.glPointSize(3.0F);
        GL11.glColor4f(0.3F, 0.8F, 1.0F, 0.8F);
        GL11.glBegin(GL11.GL_POINTS);
        for (int i = 0; i < count; i++) {
            GL11.glVertex3d(x + r * CIRCLE_COS[count][i], y + 0.05, z + r * CIRCLE_SIN[count][i]);
        }
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.disableBlend();
        GlStateManager.enableDepth();
        GlStateManager.popMatrix();
    };

    @Override
    public void onDisable() {
        this.target = null;
        this.targetYaw = Float.NaN;
    }
}