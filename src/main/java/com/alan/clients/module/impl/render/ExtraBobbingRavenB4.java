package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * Extra Bobbing，移植自 RavenB4：
 * 强制开启视角晃动，并在移动时额外增加 cameraYaw。
 */
@ModuleInfo(aliases = {"Extra Bobbing - RavenB4"}, description = "增强视角晃动（移植自 RavenB4）", category = Category.RENDER)
public final class ExtraBobbingRavenB4 extends Module {

    private final NumberValue offset = new NumberValue("Offset", this, 1.0, 0.0, 10.0, 0.1);
    private boolean previousBobbing;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null) {
            return;
        }
        aEg.gameSettings.cfG = true;
        if (aEg.thePlayer.movementInput != null
                && (aEg.thePlayer.movementInput.moveForward != 0.0F
                || aEg.thePlayer.movementInput.moveStrafe != 0.0F)) {
            aEg.thePlayer.cameraYaw += this.offset.wo().doubleValue() / 10.0;
        }
    };

    @Override
    public void onEnable() {
        this.previousBobbing = aEg.gameSettings != null && aEg.gameSettings.cfG;
        if (aEg.gameSettings != null) {
            aEg.gameSettings.cfG = true;
        }
    }

    @Override
    public void onDisable() {
        if (aEg.gameSettings != null) {
            aEg.gameSettings.cfG = this.previousBobbing;
        }
    }
}
