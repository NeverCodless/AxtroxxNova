package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;

/**
 * Velocity Hit，移植自 Slinky velocity mode 2：
 * 命中目标后把自身水平 motion 保留 60%，模拟疾跑命中减速；可 Every hit 或每个连击只一次。
 * 与 Velocity Combat - Slinky、Velocity Jump/Reduce/Delayed - Slinky 独立。
 */
@ModuleInfo(aliases = {"Velocity Hit - Slinky"}, description = "命中后保留 60% motion（Slinky Hit 变体）", category = Category.COMBAT)
public final class VelocityHitSlinky extends Module {

    private final BooleanValue everyHit = new BooleanValue("Every hit", this, false);
    private final BooleanValue requireMoving = new BooleanValue("Require moving", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);

    private boolean attackedThisTick;
    private boolean reducedThisCombo;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        this.attackedThisTick = event.getLiving() != null;
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        this.attackedThisTick = false;
        this.reducedThisCombo = false;
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer == null || !this.attackedThisTick
                || this.reducedThisCombo && !this.everyHit.wo() || !this.conditions()) {
            return;
        }
        aEg.thePlayer.motionX *= 0.6;
        aEg.thePlayer.motionZ *= 0.6;
        this.reducedThisCombo = true;
    };

    private boolean conditions() {
        if (this.requireMoving.wo() && aEg.thePlayer.moveForward <= 0.0F) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
        }
        return true;
    }
}