package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * NoBob，移植自 Augustus：
 * 重置 distanceWalkedModified，消除视野走路晃动。
 */
@ModuleInfo(aliases = {"NoBob - Augustus"}, description = "关闭走路视角晃动（移植自 Augustus）", category = Category.RENDER)
public final class NoBobAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Normal"))
            .add(new SubMode("NoScreenBobbing"))
            .setDefault("Normal");

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || !this.mode.wo().getName().equals("Normal")) {
            return;
        }
        aEg.thePlayer.distanceWalkedModified = 0.0F;
    };
}
