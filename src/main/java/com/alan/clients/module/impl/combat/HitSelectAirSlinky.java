package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.MovingObjectPosition;

/**
 * HitSelect Air，移植自 Slinky HitSelect 的 cancel_rate_air 分支：
 * 准星没锁实体时按概率取消攻击，可假挥手；只在持武器/疾跑条件满足时工作。
 * 与完整 HitSelect - Slinky（Trade/Crit 决策）并存，专用于防空点。
 */
@ModuleInfo(aliases = {"HitSelect Air - Slinky"}, description = "取消空点（移植自 Slinky）", category = Category.COMBAT)
public final class HitSelectAirSlinky extends Module {

    private final NumberValue cancelRateAir = new NumberValue("Cancel rate air", this, 50.0, 0.0, 100.0, 1.0);
    private final BooleanValue fakeSwing = new BooleanValue("Fake swing", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, false);

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return;
            }
        }
        if (this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return;
        }
        boolean entity = aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit != null;
        if (entity || ThreadLocalRandom.current().nextDouble(100.0) >= this.cancelRateAir.wo().doubleValue()) {
            return;
        }
        event.setCancelled();
        if (this.fakeSwing.wo() && !aEg.thePlayer.isUsingItem()) {
            aEg.thePlayer.swingItem();
        }
    };
}