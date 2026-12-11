package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFireball;

/**
 * AntiFireBall NoRotate，移植自 Augustus NoRotate 模式：
 * 不转视角，火球进入 Range（被遮挡时 3 格）且接近时直接攻击。
 * 与 AntiFireBall - Augustus（双模式）、AntiFireBall Rotate - Augustus 独立。
 */
@ModuleInfo(aliases = {"AntiFireBall NoRotate - Augustus"}, description = "不转向直接打火球（Augustus NoRotate 变体）", category = Category.COMBAT)
public final class AntiFireBallNoRotateAugustus extends Module {

    private final NumberValue preAimRange = new NumberValue("Pre Aim Range", this, 4.0, 0.0, 15.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 4.0, 0.0, 6.0, 0.5);
    private final NumberValue delay = new NumberValue("Delay", this, 60.0, 0.0, 400.0, 10.0);
    private final NumberValue ticksExisted = new NumberValue("Ticks Existed", this, 10.0, 0.0, 20.0, 1.0);
    private final BooleanValue notWhileDigging = new BooleanValue("Not while digging", this, false);

    private EntityFireball target;
    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.notWhileDigging.wo() && aEg.playerController.isHittingBlock) {
            return;
        }
        KillAura aura = this.e(KillAura.class);
        Scaffold scaffold = this.e(Scaffold.class);
        if (aura != null && aura.isEnabled() && aura.jE != null || scaffold != null && scaffold.isEnabled()) {
            return;
        }
        this.target = this.findTarget();
        if (this.target == null) {
            return;
        }
        double distance = aEg.thePlayer.getDistanceToEntity(this.target);
        double allowed = aEg.thePlayer.canEntityBeSeen(this.target) ? this.range.wo().doubleValue() : Math.min(3.0, this.range.wo().doubleValue());
        if (distance < allowed && System.currentTimeMillis() - this.lastAttack >= this.delay.wo().longValue()) {
            this.lastAttack = System.currentTimeMillis();
            aEg.playerController.attackEntity(aEg.thePlayer, this.target);
            aEg.thePlayer.swingItem();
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
            if (distance < best && cdx * cdx + cdy * cdy + cdz * cdz <= pdx * pdx + pdy * pdy + pdz * pdz) {
                best = distance;
                found = ((EntityFireball) (entity));
            }
        }
        return found;
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}