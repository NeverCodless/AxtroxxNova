package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;

/**
 * VehicleControl，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 骑乘任意实体（船/矿车/动物）时可用移动键自由驾驶：按视角方向平移，空格上升、潜行下降。
 * 直接改骑乘实体的 motion，不触碰玩家自身移动。
 */
@ModuleInfo(aliases = {"VehicleControl - FDPClient"}, description = "自由驾驶载具（移植自 FDPClient）", category = Category.MOVEMENT)
public final class VehicleControlFDPClient extends Module {

    private final NumberValue horizontalSpeed = new NumberValue("Horizontal Speed", this, 0.5, 0.1, 5.0, 0.05);
    private final NumberValue verticalSpeed = new NumberValue("Vertical Speed", this, 0.5, 0.1, 5.0, 0.05);
    private final NumberValue glide = new NumberValue("Glide", this, 0.0, -0.2, 0.0, 0.01);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        Entity vehicle = aEg.thePlayer.ridingEntity;
        if (vehicle == null) {
            return;
        }
        double vertical = this.glide.wo().doubleValue();
        if (aEg.gameSettings.keyBindJump.isKeyDown()) {
            vertical = this.verticalSpeed.wo().doubleValue();
        } else if (aEg.gameSettings.keyBindSneak.isKeyDown()) {
            vertical = -this.verticalSpeed.wo().doubleValue();
        }
        vehicle.motionY = vertical;

        float forward = aEg.thePlayer.movementInput.moveForward;
        float strafe = aEg.thePlayer.movementInput.moveStrafe;
        if (forward == 0.0F && strafe == 0.0F) {
            vehicle.motionX = 0.0;
            vehicle.motionZ = 0.0;
            return;
        }
        double speed = this.horizontalSpeed.wo().doubleValue();
        float yaw = aEg.thePlayer.pl + (float) Math.toDegrees(Math.atan2(-strafe, forward));
        double radians = Math.toRadians(yaw);
        vehicle.motionX = -Math.sin(radians) * speed;
        vehicle.motionZ = Math.cos(radians) * speed;
    };
}