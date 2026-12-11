package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;

/**
 * InstantStop，移植自 Raven：
 * 松开全部移动键的那一 tick 把水平速度清零，避免惯性多滑一格。
 * 只在需要停顿时生效，不改变正常移动速度。
 */
@ModuleInfo(aliases = {"InstantStop - Raven"}, description = "松键立刻停止（移植自 Raven）", category = Category.MOVEMENT)
public final class InstantStopRaven extends Module {

    private final BooleanValue onlyOnGround = new BooleanValue("Only On Ground", this, true);
    private final BooleanValue disableFlying = new BooleanValue("Disable When Flying", this, true);
    private boolean wasMoving;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        boolean moving = aEg.thePlayer.movementInput.moveForward != 0.0F
                || aEg.thePlayer.movementInput.moveStrafe != 0.0F;
        if (!moving && this.wasMoving) {
            boolean groundOk = !this.onlyOnGround.wo() || aEg.thePlayer.onGround;
            boolean flyOk = !(this.disableFlying.wo() && aEg.thePlayer.capabilities.isFlying);
            if (groundOk && flyOk) {
                aEg.thePlayer.motionX = 0.0;
                aEg.thePlayer.motionZ = 0.0;
            }
        }
        this.wasMoving = moving;
    };

    @Override
    public void onEnable() {
        this.wasMoving = false;
    }

    @Override
    public void onDisable() {
        this.wasMoving = false;
    }
}
