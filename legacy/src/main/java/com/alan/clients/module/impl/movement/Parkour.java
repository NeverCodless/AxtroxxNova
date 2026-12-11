package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.util.BlockPos;

/**
 * Parkour：走到方块边缘时自动起跳。
 * 只检查前方脚下的空气，不扫描整片地形；PreMotion 在主线程，直接 jump 安全。
 */
@ModuleInfo(aliases = {"Parkour"}, description = "边缘自动跳（OpenAugustus 参考）", category = Category.MOVEMENT)
public final class Parkour extends Module {
    private final NumberValue lookAhead = new NumberValue("Look Ahead", this, 1.0, 0.5, 3.0, 0.1);
    private final BooleanValue requireSprint = new BooleanValue("Require Sprint", this, false);

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || !aEg.thePlayer.onGround || aEg.thePlayer.isInWater()
                || aEg.thePlayer.isOnLadder() || aEg.thePlayer.capabilities.isFlying) {
            return;
        }
        if (this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return;
        }
        float forward = aEg.thePlayer.movementInput.moveForward;
        float strafe = aEg.thePlayer.movementInput.moveStrafe;
        if (Math.abs(forward) + Math.abs(strafe) < 0.1F) {
            return;
        }
        double yaw = Math.toRadians(aEg.thePlayer.pl);
        double distance = this.lookAhead.wo().doubleValue();
        double dx = (strafe * Math.cos(yaw) - forward * Math.sin(yaw)) * distance;
        double dz = (forward * Math.cos(yaw) + strafe * Math.sin(yaw)) * distance;
        BlockPos below = new BlockPos(aEg.thePlayer.posX + dx, aEg.thePlayer.posY - 0.5, aEg.thePlayer.posZ + dz);
        if (aEg.theWorld.isAirBlock(below)) {
            aEg.thePlayer.jump();
        }
    };
}