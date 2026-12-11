package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * Dolphin，移植自 Raven：
 * 水里按空格上浮、按潜行下潜，水平方向按倍率加速。
 * 只在水中生效，飞行状态、使用物品（可关）时让位给原版。
 */
@ModuleInfo(aliases = {"Dolphin - Raven"}, description = "水中加速/上浮（移植自 Raven）", category = Category.MOVEMENT)
public final class DolphinRaven extends Module {

    private final NumberValue horizontalSpeed = new NumberValue("Horizontal Speed", this, 1.0, 1.0, 8.0, 0.1);
    private final NumberValue verticalSpeed = new NumberValue("Vertical Speed", this, 1.0, 1.0, 8.0, 0.1);
    private final BooleanValue buoyant = new BooleanValue("Buoyant", this, false);
    private final BooleanValue disableUsing = new BooleanValue("Disable While Using", this, true);
    private final BooleanValue disableVerticalWhileMoving = new BooleanValue("Disable Vertical While Moving", this, false);
    private final BooleanValue forwardOnly = new BooleanValue("Forward Only", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (!aEg.thePlayer.isInWater() || aEg.thePlayer.capabilities.isFlying) {
            return;
        }
        if (this.disableUsing.wo() && aEg.thePlayer.isUsingItem()) {
            return;
        }
        if (this.forwardOnly.wo() && !aEg.gameSettings.keyBindForward.isKeyDown()) {
            return;
        }
        if (this.buoyant.wo()) {
            aEg.thePlayer.motionY = 0.0;
        }

        boolean moving = aEg.thePlayer.moveForward != 0.0F || aEg.thePlayer.moveStrafing != 0.0F;
        if (moving) {
            MoveUtil.strafe(0.078 * this.horizontalSpeed.wo().doubleValue());
            if (this.disableVerticalWhileMoving.wo()) {
                return;
            }
        }

        if (aEg.gameSettings.keyBindJump.isKeyDown()) {
            aEg.thePlayer.motionY = 0.02 + 0.04 * this.verticalSpeed.wo().doubleValue();
        } else if (!aEg.thePlayer.onGround && aEg.gameSettings.keyBindSneak.isKeyDown()) {
            // 下潜时临时禁用潜行输入，避免速度被原版潜行再削一次
            aEg.thePlayer.movementInput.sneak = false;
            aEg.thePlayer.motionY = -0.1 - 0.03 * this.verticalSpeed.wo().doubleValue();
        } else if (this.buoyant.wo()) {
            aEg.thePlayer.motionY = 0.0;
        }
    };
}
