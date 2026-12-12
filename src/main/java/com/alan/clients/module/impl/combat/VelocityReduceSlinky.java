package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.MathHelper;

/**
 * Velocity Reduce，移植自 Slinky velocity mode 0：
 * 正面受击后按 Delay tick 缩放水平 motion，支持概率、移动/武器/鼠标/目标条件。
 * 与 Velocity Combat - Slinky（四模式）、Velocity - Augustus 独立。
 */
@ModuleInfo(aliases = {"Velocity Reduce - Slinky"}, description = "延迟正面击退缩放（Slinky Reduce 变体）", category = Category.COMBAT)
public final class VelocityReduceSlinky extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final NumberValue delay = new NumberValue("Reduce Delay", this, 0.0, 0.0, 10.0, 1.0);
    private final NumberValue amount = new NumberValue("Reduce Amount", this, 0.6, 0.0, 1.0, 0.05);
    private final NumberValue fov = new NumberValue("FOV", this, 90.0, 10.0, 180.0, 1.0);
    private final BooleanValue requireMoving = new BooleanValue("Require moving", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse", this, false);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, false);

    private volatile boolean knockback;
    private int delayTicks;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (event.getPacket() instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() == aEg.thePlayer.getEntityId()
                || event.getPacket() instanceof S27PacketExplosion) {
            this.knockback = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.delayTicks <= 0) {
            if (!this.knockback || !this.conditions()
                    || ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()) {
                this.knockback = false;
                return;
            }
            double speed = Math.sqrt(aEg.thePlayer.motionX * aEg.thePlayer.motionX + aEg.thePlayer.motionZ * aEg.thePlayer.motionZ);
            if (speed == 0.0) {
                this.knockback = false;
                return;
            }
            // 参考实现：facing = -yaw*PI/180 - PI，dot = sin(facing)*motionX + cos(facing)*motionZ
            float facing = (float)(-aEg.thePlayer.pl * Math.PI / 180.0 - Math.PI);
            double dot = (Math.sin(facing) * aEg.thePlayer.motionX + Math.cos(facing) * aEg.thePlayer.motionZ) / speed;
            double angle = Math.acos(Math.max(-1.0, Math.min(1.0, dot)));
            if (angle > Math.toRadians(this.fov.wo().doubleValue())) {
                this.knockback = false;
                return;
            }
            this.delayTicks = this.delay.wo().intValue();
            if (this.delayTicks > 0) {
                return;
            }
        } else if (--this.delayTicks > 0) {
            return;
        }
        aEg.thePlayer.motionX *= this.amount.wo().doubleValue();
        aEg.thePlayer.motionZ *= this.amount.wo().doubleValue();
        this.knockback = false;
    };

    private boolean conditions() {
        if (this.requireMoving.wo() && aEg.thePlayer.moveForward <= 0.0F
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        if (this.requireTarget.wo()) {
            for (EntityPlayer player : aEg.theWorld.playerEntities) {
                if (player == aEg.thePlayer || player.getDistanceSqToEntity(aEg.thePlayer) > 36.0) {
                    continue;
                }
                float yaw = (float)Math.toDegrees(Math.atan2(player.posZ - aEg.thePlayer.posZ, player.posX - aEg.thePlayer.posX)) - 90.0F;
                if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= 90.0F) {
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.knockback = false;
        this.delayTicks = 0;
    };

    @Override
    public void onDisable() {
        this.knockback = false;
        this.delayTicks = 0;
    }
}