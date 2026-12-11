package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.MoveUtil;
import net.minecraft.client.settings.GameSettings;

/**
 * AutoParkour，移植自 NightX：
 * 在方块边缘自动起跳，避免走出平台掉下去。
 */
@ModuleInfo(aliases = {"AutoParkour"}, description = "边缘自动起跳（移植自 NightX）", category = Category.MOVEMENT)
public final class AutoParkour extends Module {

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (!MoveUtil.isMoving() || !aEg.thePlayer.onGround) {
            return;
        }
        // 主动潜行/按跳跃时不抢操作
        if (aEg.thePlayer.isSneaking() || aEg.gameSettings.keyBindSneak.isKeyDown()
                || GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)) {
            return;
        }
        // 脚下 0.5 格内没有任何碰撞箱 = 已经站在边缘
        if (!aEg.theWorld.getCollidingBoundingBoxes(aEg.thePlayer,
                aEg.thePlayer.getEntityBoundingBox().offset(0.0, -0.5, 0.0).expand(-0.001, 0.0, -0.001)).isEmpty()) {
            return;
        }
        aEg.thePlayer.jump();
    };
}
