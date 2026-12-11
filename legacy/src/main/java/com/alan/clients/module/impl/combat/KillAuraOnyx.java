package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.EntityLivingBase;

/**
 * 移植自 Onyx 的 KillAura。
 * Onyx 原版的设置名被字符串加密，这里还原为：只剑、Min/Max CPS、目标距离、命中角度、切换延迟、穿墙。
 */
@ModuleInfo(aliases = {"KillAura - Onyx"}, description = "Onyx 风格 KillAura（角度限制 + 低 CPS）", category = Category.COMBAT)
public final class KillAuraOnyx extends KillAuraBase {

    private final NumberValue minCps = new NumberValue("Min CPS", this, 7.0, 1.0, 20.0, 1.0);
    private final NumberValue maxCps = new NumberValue("Max CPS", this, 10.0, 1.0, 20.0, 1.0);
    private final NumberValue targetDistance = new NumberValue("Target Distance", this, 3.0, 3.0, 6.0, 0.05);
    private final NumberValue hitAngle = new NumberValue("Hit Angle", this, 8.0, 1.0, 45.0, 1.0);
    private final NumberValue switchDelay = new NumberValue("Switch Delay", this, 0.0, 0.0, 20.0, 1.0);

    private final BooleanValue onlySword = new BooleanValue("Only Sword", this, false);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, false);

    private int ticksSinceSwitch;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }
        if (this.onlySword.wo() && !this.holdingSword()) {
            return;
        }

        // Onyx 的 Hit Angle 是"准星偏差角"，换算成总视野锥要乘 2
        this.refreshTargets(this.targetDistance.wo().doubleValue(), true, false, false, false, false,
                this.hitAngle.wo().doubleValue() * 2.0, this.throughWalls.wo());
        if (this.candidates.isEmpty()) {
            this.target = null;
            return;
        }
        this.sortTargets(this.candidates, "Distance");

        if (this.target == null || !this.candidates.contains(this.target)
                || this.ticksSinceSwitch++ >= Math.max(0, this.switchDelay.wo().intValue())) {
            this.target = this.candidates.get(0);
            this.ticksSinceSwitch = 0;
        }

        this.rotateTo(this.target, 10.0, MovementFix.NORMAL);

        double range = this.targetDistance.wo().doubleValue();
        if (PlayerUtil.v(this.target) > range) {
            return;
        }
        if (!this.reachableNow(this.target, range, this.throughWalls.wo())) {
            return;
        }
        if (!this.canAttackNow(this.minCps.wo().doubleValue(), this.maxCps.wo().doubleValue())) {
            return;
        }
        this.doAttack(this.target, true, false);
    };

    @Override
    public void onDisable() {
        super.onDisable();
        this.ticksSinceSwitch = 0;
    }
}
