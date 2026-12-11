package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import net.minecraft.client.settings.GameSettings;

/**
 * NullMove，移植自 Raven：
 * 同时按 W+S 或 A+D 时沿用最后一次单键方向，而不是原地卡住。
 * 用于边压枪边保持移动的场合。
 */
@ModuleInfo(aliases = {"NullMove - Raven"}, description = "相反方向键不互相抵消（移植自 Raven）", category = Category.MOVEMENT)
public final class NullMoveRaven extends Module {

    private boolean prevForward;
    private boolean prevBack;
    private boolean prevLeft;
    private boolean prevRight;
    private int lastForwardSign;
    private int lastStrafeSign;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.currentScreen != null) {
            return;
        }
        boolean forward = GameSettings.isKeyDown(aEg.gameSettings.keyBindForward);
        boolean back = GameSettings.isKeyDown(aEg.gameSettings.keyBindBack);
        boolean left = GameSettings.isKeyDown(aEg.gameSettings.keyBindLeft);
        boolean right = GameSettings.isKeyDown(aEg.gameSettings.keyBindRight);

        // 记录最后一次单键方向，同时按下时优先它
        if (forward && !this.prevForward) {
            this.lastForwardSign = 1;
        }
        if (back && !this.prevBack) {
            this.lastForwardSign = -1;
        }
        if (left && !this.prevLeft) {
            this.lastStrafeSign = 1;
        }
        if (right && !this.prevRight) {
            this.lastStrafeSign = -1;
        }

        if (forward && back) {
            aEg.thePlayer.movementInput.moveForward = this.lastForwardSign >= 0 ? 1.0F : -1.0F;
        }
        if (left && right) {
            aEg.thePlayer.movementInput.moveStrafe = this.lastStrafeSign >= 0 ? 1.0F : -1.0F;
        }

        this.prevForward = forward;
        this.prevBack = back;
        this.prevLeft = left;
        this.prevRight = right;
    };

    @Override
    public void onEnable() {
        this.prevForward = false;
        this.prevBack = false;
        this.prevLeft = false;
        this.prevRight = false;
        this.lastForwardSign = 0;
        this.lastStrafeSign = 0;
    }

    @Override
    public void onDisable() {
        this.onEnable();
    }
}
