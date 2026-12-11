package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.BooleanValue;

/**
 * Sprint，移植自 Augustus：
 * 在 PreMotion 里强制把玩家设为 sprinting，作为 Augustus 风格的常驻冲刺变体。
 * 饥饿时默认忽略（不消耗饱食度继续冲刺）。
 */
@ModuleInfo(aliases = {"Sprint - Augustus"}, description = "强制冲刺（移植自 Augustus）", category = Category.MOVEMENT)
public final class SprintAugustus extends Module {

    private final BooleanValue ignoreHunger = new BooleanValue("Ignore Hunger", this, true);

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.ignoreHunger.wo() || aEg.thePlayer.getFoodStats().getFoodLevel() >= 6.0F) {
            aEg.thePlayer.setSprinting(true);
        }
    };

    @Override
    public void onDisable() {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.setSprinting(false);
        }
    }
}
