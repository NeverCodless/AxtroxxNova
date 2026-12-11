package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;

/**
 * AntiHunger，移植自 Augustus：
 * 强制把移动包设为空中，降低服务端饥饿累计。
 */
@ModuleInfo(aliases = {"AntiHunger - Augustus"}, description = "抑制饥饿（移植自 Augustus）", category = Category.PLAYER)
public final class AntiHungerAugustus extends Module {

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer != null) {
            event.setOnGround(false);
        }
    };
}
