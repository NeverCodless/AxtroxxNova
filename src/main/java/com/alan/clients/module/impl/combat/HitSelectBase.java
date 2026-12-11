package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.network.play.client.C02PacketUseEntity;

/**
 * HitSelect 公用底座，行为对照 Myau 的 HitSelect：
 * 在 C02 ATTACK 发包阶段决定这一下打不打，模式分 Second / Criticals / WTap。
 * 只拦截发包，不改本地攻击流程，因此客户端会先看到挥臂，服务器端延迟生效。
 */
public abstract class HitSelectBase extends Module {

    protected ModeValue mode;

    protected HitSelectBase(String defaultMode) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Second")).add(new SubMode("Criticals")).add(new SubMode("WTap"))
                .setDefault(defaultMode);
    }

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.dq() instanceof C02PacketUseEntity)
                || ((C02PacketUseEntity) (event.dq())).getAction() != C02PacketUseEntity.Action.ATTACK) {
            return;
        }
        Entity entity = ((C02PacketUseEntity) (event.dq())).getEntityFromWorld(aEg.theWorld);
        if (!(entity instanceof EntityLivingBase) || entity instanceof EntityLargeFireball) {
            return;
        }
        if (!this.allow(((EntityLivingBase) (entity)))) {
            event.setCancelled(true);
        }
    };

    private boolean allow(EntityLivingBase target) {
                boolean axtroxx$switch0;
        switch ((this.mode.wo().getName())) {
            case "Criticals":
                axtroxx$switch0 = this.allowCritical();
                break;
            case "WTap":
                axtroxx$switch0 = this.allowWTap();
                break;
            default:
                axtroxx$switch0 = this.allowSecond(target);
                break;
        }
return axtroxx$switch0;
    }

    /** 让第二下先落地：目标未受伤、双方都在逼近且距离够远时，扣住这一下。 */
    private boolean allowSecond(EntityLivingBase target) {
        if (target.hurtTime != 0) {
            return true;
        }
        if (aEg.thePlayer.hurtTime <= aEg.thePlayer.maxHurtTime - 1) {
            return true;
        }
        if (aEg.thePlayer.getDistanceToEntity(target) < 2.5) {
            return true;
        }
        if (!this.isMovingTowards(target, aEg.thePlayer, 60.0)
                || !this.isMovingTowards(aEg.thePlayer, target, 60.0)) {
            return true;
        }
        return false;
    }

    /** 只在能打出暴击时攻击：落地、刚受伤或正在下落。 */
    private boolean allowCritical() {
        return aEg.thePlayer.onGround || aEg.thePlayer.hurtTime != 0 || aEg.thePlayer.fallDistance > 0.0F;
    }

    /** 只在已经疾跑、贴墙或没按前进时攻击，保证 WTap 的击退。 */
    private boolean allowWTap() {
        return aEg.thePlayer.isCollidedHorizontally
                || !aEg.gameSettings.keyBindForward.isKeyDown()
                || aEg.thePlayer.isSprinting();
    }

    /** source 是否朝 target 方向移动，夹角小于 maxAngle 度。 */
    private boolean isMovingTowards(EntityLivingBase source, EntityLivingBase target, double maxAngle) {
        double mx = source.posX - source.lastTickPosX;
        double mz = source.posZ - source.lastTickPosZ;
        double moveLength = Math.sqrt(mx * mx + mz * mz);
        if (moveLength == 0.0) {
            return false;
        }
        double tx = target.posX - source.posX;
        double tz = target.posZ - source.posZ;
        double targetLength = Math.sqrt(tx * tx + tz * tz);
        if (targetLength == 0.0) {
            return false;
        }
        double dot = (mx / moveLength) * (tx / targetLength) + (mz / moveLength) * (tz / targetLength);
        return Math.toDegrees(Math.acos(Math.max(-1.0, Math.min(1.0, dot)))) <= maxAngle;
    }
}
