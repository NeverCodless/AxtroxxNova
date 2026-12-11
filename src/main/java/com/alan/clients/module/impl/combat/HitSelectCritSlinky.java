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
import net.minecraft.util.BlockPos;

/**
 * HitSelect Crit，移植自 Slinky hit_select 的 mode 1：
 * 保留下落暴击，取消上升/地面普通刀；目标受伤 2–8 tick 窗口外允许，
 * Crits allow reduce 可提前放行。只做 Crit，不含 Trade 逻辑。
 */
@ModuleInfo(aliases = {"HitSelect Crit - Slinky"}, description = "暴击窗口出刀选择（Slinky Crit 变体）", category = Category.COMBAT)
public final class HitSelectCritSlinky extends Module {

    private final NumberValue cancelRate = new NumberValue("Cancel rate", this, 50.0, 0.0, 100.0, 1.0);
    private final BooleanValue useServerTime = new BooleanValue("Use server time", this, true);
    private final BooleanValue critsAllowReduce = new BooleanValue("Crits allow reduce", this, false);
    private final BooleanValue requireDamage = new BooleanValue("Require damage", this, false);
    private final BooleanValue fakeSwing = new BooleanValue("Fake swing", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, false);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, false);

    private int ticksSinceTargetHit = 1001;
    private int lastTargetId;
    private boolean decided;
    private boolean cancelDecision;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.decided = false;
        this.cancelDecision = false;
        EntityLivingBase target = this.target();
        if (this.useServerTime.wo()) {
            if (target != null && target.hurtTime == 10) {
                this.ticksSinceTargetHit = 0;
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
        EntityLivingBase target = this.target();
        boolean outsideWindow = this.useServerTime.wo() || this.ticksSinceTargetHit < 2 || this.ticksSinceTargetHit > 8;
        boolean falling = !aEg.thePlayer.onGround && aEg.thePlayer.fallDistance > 0.0F;
        boolean rising = !aEg.thePlayer.onGround && aEg.thePlayer.motionY > 0.0 && target != null;
        if (falling && outsideWindow || rising && (!outsideWindow || this.critsAllowReduce.wo())) {
            return false;
        }
        BlockPos head = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        if (!aEg.theWorld.isAirBlock(head)) {
            return false;
        }
        if (aEg.thePlayer.onGround || falling) {
            return this.roll();
        }
        if (!this.requireDamage.wo() || aEg.thePlayer.hurtTime != 0) {
            return true;
        }
        return this.roll();
    }

    private boolean roll() {
        return this.cancelRate.wo().doubleValue() > 0.0
                && ThreadLocalRandom.current().nextDouble(100.0) < this.cancelRate.wo().doubleValue();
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
        this.ticksSinceTargetHit = 1001;
        this.decided = false;
        this.cancelDecision = false;
    }
}