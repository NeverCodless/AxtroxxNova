package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.HitSlowDownEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.MovingObjectPosition;

/**
 * KeepSprint，移植自 Augustus：
 * 攻击减速事件可分别设置地面/空中的 moveSlowdown 与是否保持 sprint。
 * Smart 模式在准星已锁近距离实体时保留原版减速，避免为了疾跑丢掉这一刀。
 */
@ModuleInfo(aliases = {"KeepSprint - Augustus"}, description = "攻击时保持疾跑（移植自 Augustus）", category = Category.COMBAT)
public final class KeepSprintAugustus extends Module {

    private final NumberValue groundSlowdown = new NumberValue("Move Slowdown On Ground", this, 1.0, 0.0, 1.0, 0.05);
    private final BooleanValue sprintOnGround = new BooleanValue("Sprint On Ground", this, true);
    private final NumberValue airSlowdown = new NumberValue("Move Slowdown In Air", this, 1.0, 0.0, 1.0, 0.05);
    private final BooleanValue sprintInAir = new BooleanValue("Sprint On Ground In Air", this, true);
    private final BooleanValue smart = new BooleanValue("Smart", this, true);

    @EventLink
    public final Listener<HitSlowDownEvent> onHitSlowDown = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.smart.wo() && aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit instanceof EntityLivingBase
                && aEg.thePlayer.getDistanceToEntity(((EntityLivingBase) (aEg.objectMouseOver.entityHit))) <= 3.0) {
            return;
        }
        if (aEg.thePlayer.onGround) {
            event.setSlowDown(this.groundSlowdown.wo().doubleValue());
            event.setSprint(this.sprintOnGround.wo());
        } else {
            event.setSlowDown(this.airSlowdown.wo().doubleValue());
            event.setSprint(this.sprintInAir.wo());
        }
    };
}