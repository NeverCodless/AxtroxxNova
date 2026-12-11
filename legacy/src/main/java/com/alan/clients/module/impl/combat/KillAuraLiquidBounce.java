package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.input.Mouse;

/**
 * 移植自 LiquidBounce (NightX) 的 KillAura。
 * 保留 Cooldown-Check / Click-Only / Min-Max CPS / Target-Range / Attack-Range /
 * RotationMode(Standard/Zero/None) / Min-Max TurnSpeed / Angle-Tick。
 * 1.8.9 没有 1.9 攻击冷却，Cooldown-Check 用"两次攻击间隔不低于 1000/20 秒"近似。
 */
@ModuleInfo(aliases = {"KillAura - LiquidBounce"}, description = "LiquidBounce 风格 KillAura（转向速度可调）", category = Category.COMBAT)
public final class KillAuraLiquidBounce extends KillAuraBase {

    private final NumberValue minCps = new NumberValue("MinCPS", this, 10.0, 1.0, 20.0, 1.0);
    private final NumberValue maxCps = new NumberValue("MaxCPS", this, 12.0, 1.0, 20.0, 1.0);
    private final NumberValue targetRange = new NumberValue("Target-Range", this, 4.5, 0.0, 9.0, 0.1);
    private final NumberValue attackRange = new NumberValue("Attack-Range", this, 3.0, 0.0, 6.0, 0.1);
    private final NumberValue maxTurnSpeed = new NumberValue("MaxTurnSpeed", this, 120.0, 0.0, 180.0, 1.0);
    private final NumberValue minTurnSpeed = new NumberValue("MinTurnSpeed", this, 100.0, 0.0, 180.0, 1.0);
    private final NumberValue angleTick = new NumberValue("Angle-Tick", this, 1.0, 1.0, 100.0, 1.0);

    private final BooleanValue coolDownCheck = new BooleanValue("Cooldown-Check", this, false);
    private final BooleanValue clickOnly = new BooleanValue("Click-Only", this, false);

    private final ModeValue rotationMode = new ModeValue("RotationMode", this)
            .add(new SubMode("Standard")).add(new SubMode("Zero")).add(new SubMode("None"))
            .setDefault("Standard");

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }
        if (this.clickOnly.wo() && !Mouse.isButtonDown(0)) {
            return;
        }

        this.refreshTargets(this.targetRange.wo().doubleValue(), true, false, false, false, false,
                360.0, false);
        if (this.candidates.isEmpty()) {
            this.target = null;
            return;
        }
        this.sortTargets(this.candidates, "Distance");
        this.target = this.candidates.get(0);

        if ("Standard".equals(this.rotationMode.wo().getName())) {
            // TurnSpeed 原版是度/秒，RotationComponent 的单位是 ×36，换算后约等于 120/12 = 10
            double avg = (this.minTurnSpeed.wo().doubleValue() + this.maxTurnSpeed.wo().doubleValue()) / 2.0;
            double perTick = Math.max(1.0, avg / 12.0 / Math.max(1.0, this.angleTick.wo().doubleValue()));
            this.rotateTo(this.target, perTick, MovementFix.NORMAL);
        } else if ("Zero".equals(this.rotationMode.wo().getName())) {
            this.rotateTo(this.target, 180.0, MovementFix.NORMAL);
        }

        if (PlayerUtil.v(this.target) > this.attackRange.wo().doubleValue()) {
            return;
        }
        if (!this.reachableNow(this.target, this.attackRange.wo().doubleValue(), false)) {
            return;
        }
        if (!this.canAttackNow(this.minCps.wo().doubleValue(), this.maxCps.wo().doubleValue())) {
            return;
        }
        if (this.coolDownCheck.wo() && System.currentTimeMillis() - this.lastAttackAt < 50L) {
            return;
        }
        this.doAttack(this.target, true, false);
    };
}
