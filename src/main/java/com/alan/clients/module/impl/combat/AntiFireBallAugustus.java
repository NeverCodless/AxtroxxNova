package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.util.MovingObjectPosition;

/**
 * AntiFireBall，移植自 Augustus：
 * 找接近中的火球，NoRotate 模式在范围内直接攻击；旋转模式先转向火球，准星锁到后再打。
 * 支持 PreAimRange/Range/Delay/TicksExisted/挖掘过滤，KillAura 有目标或 Scaffold 活动时让位。
 */
@ModuleInfo(aliases = {"AntiFireBall - Augustus"}, description = "自动拦截火球（移植自 Augustus）", category = Category.COMBAT)
public final class AntiFireBallAugustus extends Module {

    private final BooleanValue noRotate = new BooleanValue("No Rotate", this, true);
    private final NumberValue preAimRange = new NumberValue("Pre Aim Range", this, 4.0, 0.0, 15.0, 1.0);
    private final NumberValue delay = new NumberValue("Delay", this, 60.0, 0.0, 400.0, 10.0);
    private final NumberValue range = new NumberValue("Range", this, 4.0, 0.0, 6.0, 0.5);
    private final BooleanValue slowDown = new BooleanValue("Slow Down", this, true);
    private final NumberValue ticksExisted = new NumberValue("Ticks Existed", this, 10.0, 0.0, 20.0, 1.0);
    private final BooleanValue notWhileDigging = new BooleanValue("Not while digging", this, false);

    private EntityFireball target;
    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.notWhileDigging.wo() && aEg.playerController.isHittingBlock) {
            this.target = null;
            return;
        }
        KillAura aura = this.e(KillAura.class);
        Scaffold scaffold = this.e(Scaffold.class);
        if (aura != null && aura.isEnabled() && aura.jE != null || scaffold != null && scaffold.isEnabled()) {
            this.target = null;
            return;
        }
        this.target = this.findTarget();
        if (this.target == null) {
            return;
        }
        double distance = aEg.thePlayer.getDistanceToEntity(this.target);
        if (this.noRotate.wo()) {
            double allowed = aEg.thePlayer.canEntityBeSeen(this.target) ? this.range.wo().doubleValue() : Math.min(3.0, this.range.wo().doubleValue());
            if (distance < allowed && System.currentTimeMillis() - this.lastAttack >= this.delay.wo().longValue()) {
                this.attack();
            }
            return;
        }
        if (distance > this.preAimRange.wo().doubleValue()) {
            return;
        }
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        Vector2f rotations = RotationUtil.c(eyes, new Vector3d(this.target.posX, this.target.posY, this.target.posZ));
        RotationComponent.setRotations(rotations, 360.0F, MovementFix.NORMAL);
        if (aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit == this.target
                && System.currentTimeMillis() - this.lastAttack >= this.delay.wo().longValue()) {
            this.attack();
        }
    };

    private EntityFireball findTarget() {
        double maxSq = this.preAimRange.wo().doubleValue() * this.preAimRange.wo().doubleValue();
        double best = maxSq;
        EntityFireball found = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityFireball) || ((EntityFireball) (entity)).ticksExisted <= this.ticksExisted.wo().intValue()) {
                continue;
            }
            double distance = ((EntityFireball) (entity)).getDistanceSqToEntity(aEg.thePlayer);
            double pdx = ((EntityFireball) (entity)).prevPosX - aEg.thePlayer.posX;
            double pdy = ((EntityFireball) (entity)).prevPosY - aEg.thePlayer.posY;
            double pdz = ((EntityFireball) (entity)).prevPosZ - aEg.thePlayer.posZ;
            double cdx = ((EntityFireball) (entity)).posX - aEg.thePlayer.posX;
            double cdy = ((EntityFireball) (entity)).posY - aEg.thePlayer.posY;
            double cdz = ((EntityFireball) (entity)).posZ - aEg.thePlayer.posZ;
            double previous = pdx * pdx + pdy * pdy + pdz * pdz;
            double current = cdx * cdx + cdy * cdy + cdz * cdz;
            if (distance < best && current <= previous) {
                best = distance;
                found = ((EntityFireball) (entity));
            }
        }
        return found;
    }

    private void attack() {
        this.lastAttack = System.currentTimeMillis();
        if (this.slowDown.wo()) {
            aEg.playerController.attackEntity(aEg.thePlayer, this.target);
            aEg.thePlayer.swingItem();
        } else {
            PacketUtil.sendNoEvent(new C02PacketUseEntity(this.target, C02PacketUseEntity.Action.ATTACK));
            aEg.thePlayer.swingItem();
        }
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}