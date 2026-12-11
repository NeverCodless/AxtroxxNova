package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.item.ItemSword;

/**
 * NoHitDelay 公用底座：每 tick 清零 leftClickCounter，去掉 1.8 的攻击冷却。
 * Only Weapon 开启时只对剑生效，空手/挖掘时保持原版节奏。
 */
public abstract class NoHitDelayBase extends Module {

    protected BooleanValue onlyWeapon;

    protected NoHitDelayBase(boolean onlyWeaponDefault) {
        this.onlyWeapon = new BooleanValue("Only Weapon", this, onlyWeaponDefault);
    }

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (this.onlyWeapon.wo()
                && (aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemSword))) {
            return;
        }
        aEg.leftClickCounter = 0;
    };
}
