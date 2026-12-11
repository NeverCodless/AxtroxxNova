package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;

/**
 * Criticals Timer，移植自 Slinky criticals.cpp 的 timer 分支：
 * 下落且准星锁实体时降 timerSpeed 慢放，结束后按 Boost 上限把损失 tick 补回。
 */
@ModuleInfo(aliases = {"Criticals Timer - Slinky"}, description = "降速暴击（Slinky Timer 变体）", category = Category.COMBAT)
public final class CriticalsTimerSlinky extends Module {

    private final NumberValue timerSpeed = new NumberValue("Timer Speed", this, 0.5, 0.1, 1.0, 0.05);
    private final NumberValue boost = new NumberValue("Boost", this, 5.0, 0.0, 20.0, 1.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse pressed", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireAttack = new BooleanValue("Require recent attack", this, true);

    private int rollCooldown;
    private boolean lastRoll;
    private int lastAttackTick = Integer.MIN_VALUE;
    private double accumulatedBoost;
    private boolean modified;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer != null) {
            this.lastAttackTick = aEg.thePlayer.ticksExisted;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.rollCooldown > 0) {
            this.rollCooldown--;
        } else {
            this.rollCooldown = 10;
            this.lastRoll = ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue();
        }
        boolean act = this.lastRoll
                && (!this.requireAttack.wo() || aEg.thePlayer.ticksExisted - this.lastAttackTick < 11)
                && (!this.requireMouse.wo() || aEg.gameSettings.cgK.isKeyDown())
                && (!this.requireWeapon.wo() || this.holdingWeapon());
        boolean slow = act && !aEg.thePlayer.onGround && aEg.thePlayer.motionY < 0.0
                && aEg.thePlayer.hurtTime != 10
                && aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY;
        if (slow) {
            aEg.timer.dzD = this.timerSpeed.wo().floatValue();
            this.accumulatedBoost = Math.min(this.boost.wo().doubleValue(),
                    this.accumulatedBoost + (1.0 - this.timerSpeed.wo().doubleValue()) * 0.05);
            this.modified = true;
        } else if (this.modified) {
            aEg.timer.dzD = 1.0F;
            this.modified = false;
        }
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.modified) {
            aEg.timer.dzD = 1.0F;
            this.modified = false;
        }
        if (this.accumulatedBoost >= 1.0) {
            int whole = (int)this.accumulatedBoost;
            aEg.timer.dzE += whole;
            this.accumulatedBoost -= whole;
        }
    };

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
        // 关闭时必须把全局 timer 倍率复位，否则会永久沿用本模块最后一次写入的档位
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
    }

    private void reset() {
        if (aEg.thePlayer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.modified = false;
        this.accumulatedBoost = 0.0;
        this.rollCooldown = 0;
        this.lastRoll = false;
    }
}