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
 * 移植自 Vape v4 的 KillAura。
 * 保留 Vape 的双距离模型（Swing Range 负责挥空、Attack Range 负责真打）
 * 与 Max angle / Max targets / Target Mode 排序。
 * 物品白名单（Limit to items）未移植，避免依赖 Vape 的物品系统。
 */
@ModuleInfo(aliases = {"KillAura - Vape"}, description = "Vape 风格 KillAura（Swing/Attack 双距离 + 目标排序）", category = Category.COMBAT)
public final class KillAuraVape extends KillAuraBase {

    private final NumberValue swingRange = new NumberValue("Swing Range", this, 4.0, 0.0, 6.0, 0.1);
    private final NumberValue attackRange = new NumberValue("Attack Range", this, 3.5, 0.0, 6.0, 0.1);
    private final NumberValue minAps = new NumberValue("Min APS", this, 6.0, 1.0, 20.0, 0.1);
    private final NumberValue maxAps = new NumberValue("Max APS", this, 13.0, 1.0, 20.0, 0.1);
    private final NumberValue maxAngle = new NumberValue("Max Angle", this, 90.0, 1.0, 360.0, 1.0);
    private final NumberValue maxTargets = new NumberValue("Max Targets", this, 1.0, 1.0, 6.0, 1.0);

    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue invisibles = new BooleanValue("Invisibles", this, false);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    private final BooleanValue animals = new BooleanValue("Animals", this, false);
    private final BooleanValue requireMouseDown = new BooleanValue("Require Mouse Down", this, false);
    private final BooleanValue guiCheck = new BooleanValue("GUI Check", this, true);
    private final BooleanValue perfectSwing = new BooleanValue("Perfect Swing", this, true);
    private final BooleanValue keepSprint = new BooleanValue("Keep Sprint", this, false);

    private final ModeValue targetMode = new ModeValue("Target Mode", this)
            .add(new SubMode("Distance")).add(new SubMode("Yaw")).add(new SubMode("Armor"))
            .add(new SubMode("Threat")).add(new SubMode("Health")).setDefault("Distance");

    private int switchIndex;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }
        if (this.guiCheck.wo() && aEg.currentScreen != null) {
            return;
        }
        if (this.requireMouseDown.wo() && !Mouse.isButtonDown(0)) {
            return;
        }

        double swing = this.swingRange.wo().doubleValue();
        this.refreshTargets(swing, this.players.wo(), this.invisibles.wo(),
                this.animals.wo(), this.mobs.wo(), false,
                this.maxAngle.wo().doubleValue() * 2.0, false);
        if (this.candidates.isEmpty()) {
            this.target = null;
            return;
        }
        this.sortTargets(this.candidates, this.targetMode.wo().getName());

        int limit = Math.min(Math.max(1, this.maxTargets.wo().intValue()), this.candidates.size());
        if (this.target == null || !this.candidates.subList(0, limit).contains(this.target)) {
            this.switchIndex = 0;
            this.target = this.candidates.get(0);
        }

        double attack = this.attackRange.wo().doubleValue();
        boolean inAttackRange = PlayerUtil.v(this.target) <= attack;

        // 超出攻击距离但在挥空距离内：只挥手臂，模拟 Vape 的 perfect swing
        if (!inAttackRange) {
            if (this.perfectSwing.wo()) {
                this.rotateTo(this.target, 10.0, MovementFix.NORMAL);
                this.swingThrottled();
            }
            return;
        }

        this.rotateTo(this.target, 10.0, MovementFix.NORMAL);
        if (!this.reachableNow(this.target, attack, false)) {
            return;
        }
        if (!this.canAttackNow(this.minAps.wo().doubleValue(), this.maxAps.wo().doubleValue())) {
            return;
        }
        this.doAttack(this.target, true, this.keepSprint.wo());

        // 多目标：按排序轮换，最多 maxTargets 个
        if (limit > 1 && this.attackCount >= 1) {
            this.switchIndex = (this.switchIndex + 1) % limit;
            this.target = this.candidates.get(this.switchIndex);
            this.attackCount = 0;
        }
    };

    @Override
    public void onDisable() {
        super.onDisable();
        this.switchIndex = 0;
    }
}
