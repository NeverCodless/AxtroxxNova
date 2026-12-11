package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;

/**
 * NoWeb，移植自 MoonLight：
 * 1.8.9 的蜘蛛网减速完全由 Entity.isInWeb 决定，
 * 每 tick 在移动前后把它按回 false，就能保持正常移动速度。
 */
@ModuleInfo(aliases = {"NoWeb - MoonLight"}, description = "免疫蜘蛛网减速（移植自 MoonLight）", category = Category.MOVEMENT)
public final class NoWebMoonLight extends Module {

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.isInWeb = false;
        }
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.isInWeb = false;
        }
    };
}
