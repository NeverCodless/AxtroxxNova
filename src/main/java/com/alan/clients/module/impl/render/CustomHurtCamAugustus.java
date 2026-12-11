package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * CustomHurtCam，移植自 Augustus：
 * 用 TickEvent 控制受击镜头抖动的衰减速率，strength 为正值时强化，负值时淡化。
 */
@ModuleInfo(aliases = {"CustomHurtCam - Augustus"}, description = "受击镜头自定义（移植自 Augustus）", category = Category.RENDER)
public final class CustomHurtCamAugustus extends Module {

    private final NumberValue strength = new NumberValue("Strength", this, 0.0, -35.0, 35.0, 1.0);
    private final BooleanValue removeAtDeath = new BooleanValue("Remove At Death", this, true);

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.thePlayer.hurtTime <= 0) {
            return;
        }
        if (this.removeAtDeath.wo() && aEg.thePlayer.isDead) {
            aEg.thePlayer.hurtTime = 0;
            aEg.thePlayer.attackedAtYaw = 0.0F;
            return;
        }
        float target = (float) this.strength.wo().doubleValue();
        if (target > 0.0F) {
            aEg.thePlayer.hurtTime = Math.min(Math.max(aEg.thePlayer.hurtTime, 1), Math.max(1, Math.round(target)));
        } else if (target < 0.0F) {
            aEg.thePlayer.hurtTime = Math.max(0, aEg.thePlayer.hurtTime + Math.round(target));
        }
    };
}
