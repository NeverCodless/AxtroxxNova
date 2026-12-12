package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.BlinkComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.velocity.GrimReduceVelocity;
import com.alan.clients.module.impl.combat.velocity.GrimVelocity;
import com.alan.clients.module.impl.combat.velocity.WatchdogPredictionVelocity;
import com.alan.clients.module.impl.combat.velocity.WatchdogVelocity;
import com.alan.clients.module.impl.movement.Speed;
import com.alan.clients.module.impl.movement.speed.GrimSpeed;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.animation.Animation;
import com.alan.clients.util.animation.Easing;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.component.impl.combat.TargetComponent;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S14PacketEntity;
import net.minecraft.network.play.server.z;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

@ModuleInfo(aliases = {"module.combat.legitreach.name", "Back Track"}, description = "module.combat.legitreach.description", category = Category.COMBAT)
public final class LegitReach extends Module {
    public static AxisAlignedBB realTargetBoundingBox;
    public NumberValue maxPingSpoof = new NumberValue("Max Ping Spoof", this, 1000, 50, 10000, 1);
    public BooleanValue renderRealLocation = new BooleanValue("Render Real Location", this, true);
    public BooleanValue watchdogMode = new BooleanValue("Watchdog Mode", this, false);
    // Netty 线程按 S14/S18 增量更新真实坐标，主线程每 tick 读取；
    // 原先共用一个可变 Vec3 会被两个线程原地改写，且 targetEntity 可能读到 null。
    private volatile double realX;
    private volatile double realY;
    private volatile double realZ;
    private volatile int targetEntityId = -1;
    private final Animation xAnimation = new Animation(Easing.LINEAR, 50L);
    private final Animation yAnimation = new Animation(Easing.LINEAR, 50L);
    private final Animation zAnimation = new Animation(Easing.LINEAR, 50L);
    public Entity targetEntity;
    public boolean isActive;
    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = var1 -> {
        List list = TargetComponent.f(9.0);
        if (list.isEmpty()) {
            this.isActive = true;
            this.targetEntity = null;
            this.targetEntityId = -1;
        } else {
            Entity entity = (Entity)list.get(0);
            if (entity != this.targetEntity) {
                this.targetEntity = entity;
                this.targetEntityId = entity.getEntityId();
                this.realX = entity.posX;
                this.realY = entity.posY;
                this.realZ = entity.posZ;
            }

            Speed speed = this.e(Speed.class);
            boolean flag = speed.isEnabled() && speed.getMode().wo() instanceof GrimSpeed && ((GrimSpeed)speed.getMode().wo()).fastFall.wo();
            if (this.targetEntity != null
                && (aEg.thePlayer.isSwingInProgress || this.e(KillAura.class).isEnabled())
                && !flag
                && !WatchdogVelocity.dj
                && !WatchdogPredictionVelocity.dj
                && !GrimVelocity.dj
                && !GrimReduceVelocity.dj) {
                double d0 = this.targetEntity.width / 2.0;
                double d1 = this.targetEntity.height;
                realTargetBoundingBox = new AxisAlignedBB(
                    this.realX - d0,
                    this.realY,
                    this.realZ - d0,
                    this.realX + d0,
                    this.realY + d1,
                    this.realZ + d0
                );
                double d2 = distanceToPlayer(this.realX, this.realY, this.realZ);
                double d3 = this.targetEntity.getDistanceToEntity(aEg.thePlayer);
                boolean flag1;
                if (this.watchdogMode.wo()) {
                    flag1 = d2 > d3
                        && d2 > 2.5
                        && d2 < 4.4
                        && !WatchdogVelocity.dj
                        && !WatchdogPredictionVelocity.dj
                        && !GrimVelocity.dj
                        && !GrimReduceVelocity.dj
                        && aEg.thePlayer.ae > 2;
                } else {
                    flag1 = d2 > d3 && d2 > 2.5 && d2 < 6.0 && !WatchdogPredictionVelocity.dj && !GrimVelocity.dj && !GrimReduceVelocity.dj;
                }

                if (flag1) {
                    BlinkComponent.a(this.maxPingSpoof.wo().intValue(), true, true, false, true);
                } else {
                    BlinkComponent.disable();
                    BlinkComponent.dispatch();
                }
            }
        }
    };
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceiveEvent = var1 -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Packet packet = var1.getPacket();
        int id = this.targetEntityId;
        if (id == -1) {
            return;
        }
        if (packet instanceof S14PacketEntity) {
            if (((S14PacketEntity) (packet)).entityId == id) {
                this.realX += ((S14PacketEntity) (packet)).agC() / 32.0;
                this.realY += ((S14PacketEntity) (packet)).agD() / 32.0;
                this.realZ += ((S14PacketEntity) (packet)).agE() / 32.0;
            }
        } else if (packet instanceof z && ((z) (packet)).getEntityId() == id) {
            this.realX = ((z) (packet)).we() / 32.0;
            this.realY = ((z) (packet)).wf() / 32.0;
            this.realZ = ((z) (packet)).wi() / 32.0;
        }
    };
    @EventLink
    public final Listener<Render2DEvent> onRender2D = var1 -> {
        if (this.targetEntity != null && aEg.thePlayer != null && this.targetEntity.worldObj == aEg.theWorld) {
            double d0 = distanceToPlayer(this.realX, this.realY, this.realZ);
            double d1 = this.targetEntity.getDistanceToEntity(aEg.thePlayer);
            boolean flag;
            if (this.watchdogMode.wo()) {
                flag = d0 > d1 && d0 > 2.8 && d0 < 4.4 && !WatchdogVelocity.dj;
            } else {
                flag = d0 > d1 && d0 > 2.5 && d0 < 6.0;
            }

            if (aEg.thePlayer.isSwingInProgress && flag && d0 > 3.0 && this.watchdogMode.wo()) {
                aEg.fontRendererObj.b("Reach: " + d0, aEg.jY.getScaledWidth() / 2.0, aEg.jY.getScaledHeight() / 2.0 + 20.0, -1);
            }
        }
    };
    @EventLink
    public final Listener<Render3DEvent> onRender3D = var1 -> {
        if (this.targetEntity != null && this.renderRealLocation.wo() && this.targetEntity.worldObj == aEg.theWorld) {
            if (this.watchdogMode.wo()) {
                this.xAnimation.setDuration(0L);
                this.yAnimation.setDuration(0L);
                this.zAnimation.setDuration(0L);
            } else {
                this.xAnimation.setDuration(150L);
                this.yAnimation.setDuration(150L);
                this.zAnimation.setDuration(150L);
            }

            this.xAnimation.Q(this.realX);
            this.yAnimation.Q(this.realY);
            this.zAnimation.Q(this.realZ);
            GlStateManager.pushMatrix();
            GlStateManager.pushAttrib();
            GlStateManager.enableBlend();
            GlStateManager.disableTexture2D();
            GlStateManager.disableLighting();
            GL11.glDepthMask(false);
            double d0 = 0.14;
            RenderUtil.color(ColorUtil.withAlpha(this.rz().rA(), 50));
            RenderUtil.drawBoundingBox(
                aEg.thePlayer
                    .getEntityBoundingBox()
                    .offset(-aEg.thePlayer.posX, -aEg.thePlayer.posY, -aEg.thePlayer.posZ)
                    .offset(this.xAnimation.getValue(), this.yAnimation.getValue(), this.zAnimation.getValue())
                    .expand(d0, d0, d0)
            );
            GlStateManager.enableTexture2D();
            GlStateManager.enableLighting();
            GlStateManager.disableBlend();
            GL11.glDepthMask(true);
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
            GlStateManager.resetColor();
        }
    };

    /** 等价于 Vec3#N(EntityPlayer)：本坐标到玩家脚底坐标的距离。 */
    private double distanceToPlayer(double x, double y, double z) {
        double dx = x - aEg.thePlayer.posX;
        double dy = y - aEg.thePlayer.posY;
        double dz = z - aEg.thePlayer.posZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @Override
    public void onDisable() {
        this.targetEntity = null;
        this.targetEntityId = -1;
        this.isActive = false;
    }

    public LegitReach() {
    }
}
