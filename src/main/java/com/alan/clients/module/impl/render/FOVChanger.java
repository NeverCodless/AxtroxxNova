package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * FOVChanger：常驻修改视角 FOV，禁用时恢复原值。
 * 与 Zoom 同时开启会抢同一个 fovSetting，建议只开一个。
 */
@ModuleInfo(aliases = {"FOVChanger"}, description = "常驻视角 FOV", category = Category.RENDER)
public final class FOVChanger extends Module {
    private final NumberValue fov = new NumberValue("FOV", this, 90.0, 30.0, 120.0, 1.0);
    private float previousFov = -1.0F;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.gameSettings != null) {
            aEg.gameSettings.fovSetting = this.fov.wo().floatValue();
        }
    };

    @Override
    public void onEnable() {
        if (aEg.gameSettings != null) {
            this.previousFov = aEg.gameSettings.fovSetting;
        }
    }

    @Override
    public void onDisable() {
        if (aEg.gameSettings != null && this.previousFov >= 0.0F) {
            aEg.gameSettings.fovSetting = this.previousFov;
        }
    }
}