package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;

/**
 * HitSelect，移植自 Slinky C++：
 * Trade：目标刚被命中后等 Wait for damage，自己受击时额外延长 Trades delay，再按 Cancel rate 放行。
 * Crit：优先保留下落暴击，取消上升/地面上的普通 hit，可按 Crits allow reduce 提前放行。
 * 每 tick 只决策一次；取消时可 Fake swing 保持手感。
 */
@ModuleInfo(aliases = {"HitSelect - Slinky"}, description = "选择性出刀（移植自 Slinky）", category = Category.COMBAT)
public final class HitSelectSlinky extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Trade")).add(new SubMode("Crit")).setDefault("Trade");
    private final NumberValue cancelRate = new NumberValue("Cancel rate", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue cancelRateAir = new NumberValue("Cancel rate air", this, 0.0, 0.0, 100.0, 1.0);
    private final NumberValue pauseDur = new NumberValue("Pause dur", this, 2.0, 0.0, 10.0, 0.5);
    private final NumberValue waitForDamageDur = new NumberValue("Wait for damage dur", this, 2.0, 0.0, 10.0, 0.5);
    private final NumberValue tradesDelay = new NumberValue("Trades delay", this, 2.0, 0.0, 10.0, 0.5);
    private final BooleanValue useServerTime = new BooleanValue("Use server time", this, true);
    private final BooleanValue fakeSwing = new BooleanValue("Fake swing", this, true);
    private final BooleanValue critsAllowReduce = new BooleanValue("Crits allow reduce", this, false);
    private final BooleanValue requireDamage = new BooleanValue("Require damage", this, false);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, false);

    private boolean decidedThisTick;
    private boolean cancelDecision;
    private int calmTicks;
    private int ticksSinceTargetHit = 1001;
    private int waitDamageCounter;
    private boolean targetJustGotHit;
    private int lastTargetId;
    private int lastAttackTick = Integer.MIN_VALUE;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.decidedThisTick = false;
        this.cancelDecision = false;
        this.calmTicks = aEg.thePlayer.hurtTime == 0 ? this.calmTicks + 1 : 0;
        EntityLivingBase target = this.target();
        if (this.useServerTime.wo()) {
            if (target != null && target.hurtTime == 10) {
                this.ticksSinceTargetHit = 0;
                this.targetJustGotHit = true;
            } else {
                this.ticksSinceTargetHit++;
            }
        } else {
            int id = target != null ? target.getEntityId() : 0;
            if (id == this.lastTargetId) {
                this.ticksSinceTargetHit++;
            } else {
                this.lastTargetId = id;
                this.ticksSinceTargetHit = 1001;
            }
            if (aEg.thePlayer.ticksExisted == this.lastAttackTick) {
                this.ticksSinceTargetHit = 0;
            }
        }
    };

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer != null) {
            this.lastAttackTick = aEg.thePlayer.ticksExisted;
        }
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.decidedThisTick) {
            if (this.cancelDecision) {
                this.cancel(event);
            }
            return;
        }
        this.decidedThisTick = true;
        this.cancelDecision = this.decide();
        if (this.cancelDecision) {
            this.cancel(event);
        }
    };

    private boolean decide() {
        if (this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        MovingObjectPosition over = aEg.objectMouseOver;
        if (over != null && over.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            return false;
        }
        boolean noEntity = over == null || over.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY || over.entityHit == null;
        if (noEntity && this.roll(this.cancelRateAir.wo().doubleValue())) {
            return true;
        }
        EntityLivingBase target = this.target();
        int pause = this.randomRound(this.pauseDur.wo().doubleValue());
        boolean rising = !aEg.thePlayer.onGround && aEg.thePlayer.motionY > 0.0 && target != null;
        if ("Crit".equals(this.mode.wo().getName())) {
            boolean outsideWindow = this.useServerTime.wo() || this.ticksSinceTargetHit < 2 || this.ticksSinceTargetHit > 8;
            boolean falling = !aEg.thePlayer.onGround && aEg.thePlayer.fallDistance > 0.0F;
            if (falling && outsideWindow || rising && (!outsideWindow || this.critsAllowReduce.wo())) {
                return false;
            }
            if (this.headBlocked()) {
                return false;
            }
            if (aEg.thePlayer.onGround || falling) {
                return this.rollAfterPause(pause);
            }
            if (!this.requireDamage.wo() || aEg.thePlayer.hurtTime != 0) {
                return true;
            }
            return this.rollAfterPause(pause);
        }
        if (rising) {
            return false;
        }
        if (this.ticksSinceTargetHit < 15) {
            this.waitDamageCounter = 0;
        } else if (!noEntity && ++this.waitDamageCounter <= this.randomRound(this.waitForDamageDur.wo().doubleValue())) {
            return true;
        }
        if (this.calmTicks <= 9) {
            pause += this.randomRound(this.tradesDelay.wo().doubleValue());
        }
        if (this.targetJustGotHit) {
            this.targetJustGotHit = false;
            return false;
        }
        return this.rollAfterPause(pause);
    }

    private boolean rollAfterPause(int pause) {
        return pause > this.ticksSinceTargetHit + 1 && this.roll(this.cancelRate.wo().doubleValue());
    }

    private boolean roll(double chance) {
        return chance > 0.0 && ThreadLocalRandom.current().nextDouble(100.0) < chance;
    }

    private int randomRound(double value) {
        int whole = (int)value;
        return whole + (ThreadLocalRandom.current().nextDouble() < value - whole ? 1 : 0);
    }

    private EntityLivingBase target() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return aura.jE;
        }
        return aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit instanceof EntityLivingBase
                ? ((EntityLivingBase) (aEg.objectMouseOver.entityHit)) : null;
    }

    private boolean headBlocked() {
        BlockPos pos = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        return !aEg.theWorld.isAirBlock(pos);
    }

    private void cancel(AttackEvent event) {
        event.setCancelled();
        if (this.fakeSwing.wo() && !aEg.thePlayer.isUsingItem()) {
            aEg.thePlayer.swingItem();
        }
    }

    @Override
    public void onDisable() {
        this.decidedThisTick = false;
        this.cancelDecision = false;
        this.calmTicks = 0;
        this.ticksSinceTargetHit = 1001;
        this.waitDamageCounter = 0;
        this.targetJustGotHit = false;
    }
}