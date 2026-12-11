package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;

/**
 * JumpReset，移植自 RavenB4：
 * S12 击退包记录水平击退，S27 爆炸 6 格内本 tick 不触发；下一 tick 地面疾跑时，
 * 若跳跃后水平击退至少减少 3%，按 Chance 跳。可 minimize vertical / only targeting。
 * 与 Raven 的 JumpResetRaven、LeaderClient 的 JumpReset 触发条件和 helps 判定不同。
 */
@ModuleInfo(aliases = {"JumpReset - RavenB4"}, description = "击退减益跳跃（移植自 RavenB4）", category = Category.COMBAT)
public final class JumpResetRavenB4 extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue minimizeVertical = new BooleanValue("Minimize vertical", this, true);
    private final BooleanValue onlyWhileTargeting = new BooleanValue("Only while targeting", this, true);

    private volatile boolean pending;
    private volatile long explosionAt;
    private volatile double kbX;
    private volatile double kbZ;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (event.getPacket() instanceof S27PacketExplosion
                && aEg.thePlayer.getDistanceSq(((S27PacketExplosion) (event.getPacket())).getX(), ((S27PacketExplosion) (event.getPacket())).getY(), ((S27PacketExplosion) (event.getPacket())).getZ()) <= 36.0) {
            this.explosionAt = System.currentTimeMillis();
            return;
        }
        if (!(event.getPacket() instanceof S12PacketEntityVelocity)
                || ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() != aEg.thePlayer.getEntityId()) {
            return;
        }
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || aEg.thePlayer == null
                    || System.currentTimeMillis() - this.explosionAt < 100L) {
                return;
            }
            if (this.minimizeVertical.wo() && ((S12PacketEntityVelocity) (event.getPacket())).getMotionY() < 3000) {
                return;
            }
            this.kbX = ((S12PacketEntityVelocity) (event.getPacket())).getMotionX() / 8000.0;
            this.kbZ = ((S12PacketEntityVelocity) (event.getPacket())).getMotionZ() / 8000.0;
            this.pending = true;
        });
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.pending) {
            this.pending = false;
            if (aEg.thePlayer.onGround && aEg.thePlayer.isSprinting()
                    && !aEg.thePlayer.isInWater() && !aEg.thePlayer.isInLava() && !aEg.thePlayer.isRiding()
                    && !aEg.thePlayer.isPotionActive(Potion.jump)
                    && (!this.onlyWhileTargeting.wo() || this.hasTarget())
                    && ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue()
                    && this.helps()) {
                aEg.thePlayer.movementInput.jump = true;
            }
        }
    };

    private boolean hasTarget() {
        if (aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit instanceof net.minecraft.entity.player.EntityPlayer) {
            return true;
        }
        KillAura aura = this.e(KillAura.class);
        return aura != null && aura.isEnabled() && aura.jE instanceof net.minecraft.entity.player.EntityPlayer;
    }

    private boolean helps() {
        double kb = Math.sqrt(this.kbX * this.kbX + this.kbZ * this.kbZ);
        if (kb == 0.0) {
            return false;
        }
        float yaw = MathHelper.wrapAngleTo180_float(aEg.thePlayer.pl);
        double radians = Math.toRadians(yaw);
        double nx = this.kbX - Math.sin(radians) * 0.2;
        double nz = this.kbZ + Math.cos(radians) * 0.2;
        double after = Math.sqrt(nx * nx + nz * nz);
        return (kb - after) / kb >= 0.03;
    }

    @Override
    public void onDisable() {
        this.pending = false;
        this.explosionAt = 0L;
    }
}