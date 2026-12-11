package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.SlowDownEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSword;

/**
 * NoSlow，移植自 Augustus：
 * 使用物品时把移动输入乘以可配置倍数。MC 默认倍数是 0.2（保留 20% 速度），
 * 所以默认值取 0.2 与原版一致；调到 1.0 等于完全取消减速。
 */
@ModuleInfo(aliases = {"NoSlow - Augustus"}, description = "使用物品时的移动倍率（移植自 Augustus）", category = Category.MOVEMENT)
public final class NoSlowAugustus extends Module {

    private final NumberValue swordForward = new NumberValue("Sword Forward", this, 0.2, 0.2, 1.0, 0.05);
    private final NumberValue swordStrafe = new NumberValue("Sword Strafe", this, 0.2, 0.2, 1.0, 0.05);
    private final NumberValue bowForward = new NumberValue("Bow Forward", this, 0.2, 0.2, 1.0, 0.05);
    private final NumberValue bowStrafe = new NumberValue("Bow Strafe", this, 0.2, 0.2, 1.0, 0.05);
    private final NumberValue restForward = new NumberValue("Rest Forward", this, 0.2, 0.2, 1.0, 0.05);
    private final NumberValue restStrafe = new NumberValue("Rest Strafe", this, 0.2, 0.2, 1.0, 0.05);
    private final BooleanValue onlyOnGround = new BooleanValue("Only On Ground", this, false);

    @EventLink
    public final Listener<SlowDownEvent> onSlowDown = event -> {
        if (!event.db() || aEg.thePlayer == null || aEg.thePlayer.getHeldItem() == null) {
            return;
        }
        if (this.onlyOnGround.wo() && !aEg.thePlayer.onGround) {
            return;
        }
        net.minecraft.item.Item item = aEg.thePlayer.getHeldItem().getItem();
        float forward;
        float strafe;
        if (item instanceof ItemSword) {
            forward = this.swordForward.wo().floatValue();
            strafe = this.swordStrafe.wo().floatValue();
        } else if (item instanceof ItemBow) {
            forward = this.bowForward.wo().floatValue();
            strafe = this.bowStrafe.wo().floatValue();
        } else {
            forward = this.restForward.wo().floatValue();
            strafe = this.restStrafe.wo().floatValue();
        }
        event.setForwardMultiplier(forward);
        event.setStrafeMultiplier(strafe);
    };
}
