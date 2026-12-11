package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;

/**
 * HitSelect Trade，移植自 Slinky hit_select 的 mode 0：
 * 目标刚被命中后等待，自己受击时延长；按 Cancel rate 决定是否取消本刀，可选假挥手。
 * 只做 Trade 逻辑，不含 Crit 窗口。
 */
@ModuleInfo(aliases = {"HitSelect Trade - Slinky"}, description = "交易型出刀选择（Slinky Trade 变体）", category = Category.COMBAT)
public final class HitSelectTradeSlinky extends Module {

    private final NumberValue cancelRate = new NumberValue("Cancel rate", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue pauseDur = new NumberValue("Pause dur", this, 2.0, 0.0, 10.0, 0.5);
    private final NumberValue waitForDamageDur = new NumberValue("Wait for damage dur", this, 2.0, 0.0, 10.0, 0.5);
    private final NumberValue tradesDelay = new NumberValue("Trades delay", this, 2.0, 0.0, 10.0, 0.5);
    private final BooleanValue useServerTime = new BooleanValue("Use server time", this, true);
    private final BooleanValue fakeSwing = new BooleanValue("Fake swing", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, false);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, false);

    private boolean decided;
    private boolean cancelDecision;
    private int calmTicks;
    private int ticksSinceTargetHit = 1001;
    private int waitDamageCounter;
    private boolean targetJustHit;
    private int lastTargetId;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.decided = false;
        this.cancelDecision = false;
        this.calmTicks = aEg.thePlayer.hurtTime == 0 ? this.calmTicks + 1 : 0;
        EntityLivingBase target = this.target();
        if (this.useServerTime.wo()) {
            if (target != null && target.hurtTime == 10) {
                this.ticksSinceTargetHit = 0;
                this.targetJustHit = true;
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
        }
    };

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.decided) {
            if (this.cancelDecision) {
                this.cancel(event);
            }
            return;
        }
        this.decided = true;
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
        boolean noEntity = aEg.objectMouseOver == null
                || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY
                || aEg.objectMouseOver.entityHit == null;
        int pause = this.randomRound(this.pauseDur.wo().doubleValue());
        if (this.ticksSinceTargetHit < 15) {
            this.waitDamageCounter = 0;
        } else if (!noEntity && ++this.waitDamageCounter <= this.randomRound(this.waitForDamageDur.wo().doubleValue())) {
            return true;
        }
        if (this.calmTicks <= 9) {
            pause += this.randomRound(this.tradesDelay.wo().doubleValue());
        }
        if (this.targetJustHit) {
            this.targetJustHit = false;
            return false;
        }
        return pause > this.ticksSinceTargetHit + 1 && this.roll(this.cancelRate.wo().doubleValue());
    }

    private int randomRound(double value) {
        int whole = (int)value;
        return whole + (ThreadLocalRandom.current().nextDouble() < value - whole ? 1 : 0);
    }

    private boolean roll(double chance) {
        return chance > 0.0 && ThreadLocalRandom.current().nextDouble(100.0) < chance;
    }

    private EntityLivingBase target() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return aura.jE;
        }
        return aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit instanceof EntityLivingBase ? ((EntityLivingBase) (aEg.objectMouseOver.entityHit)) : null;
    }

    private void cancel(AttackEvent event) {
        event.setCancelled();
        if (this.fakeSwing.wo() && !aEg.thePlayer.isUsingItem()) {
            aEg.thePlayer.swingItem();
        }
    }

    @Override
    public void onDisable() {
        this.decided = false;
        this.cancelDecision = false;
        this.ticksSinceTargetHit = 1001;
        this.waitDamageCounter = 0;
        this.targetJustHit = false;
    }
}