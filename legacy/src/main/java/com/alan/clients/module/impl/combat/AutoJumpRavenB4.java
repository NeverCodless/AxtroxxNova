package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

/**
 * AutoJump，移植自 RavenB4：
 * 地面且前方下一 tick 没有碰撞盒时自动按住跳跃键；Stop while sneaking 可禁止潜行触发。
 * 只在“脚下会踩空”时跳，不会平白跳。
 */
@ModuleInfo(aliases = {"AutoJump - RavenB4"}, description = "踩空前自动跳（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoJumpRavenB4 extends Module {

    private final BooleanValue stopWhileSneaking = new BooleanValue("Stop while sneaking", this, true);

    private boolean jumping;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.release();
            return;
        }
        if (!aEg.thePlayer.onGround || this.stopWhileSneaking.wo() && aEg.thePlayer.isSneaking()) {
            this.release();
            return;
        }
        boolean noGroundAhead = aEg.theWorld.getCollidingBoundingBoxes(aEg.thePlayer,
                aEg.thePlayer.getEntityBoundingBox().offset(aEg.thePlayer.motionX / 3.0, -1.0, aEg.thePlayer.motionZ / 3.0)).isEmpty();
        if (noGroundAhead) {
            this.jumping = true;
            KeyBinding.setKeyBindState(aEg.gameSettings.keyBindJump.getKeyCode(), true);
        } else {
            this.release();
        }
    };

    private void release() {
        if (this.jumping && aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.keyBindJump.getKeyCode(),
                    GameSettings.isKeyDown(aEg.gameSettings.keyBindJump));
        }
        this.jumping = false;
    }

    @Override
    public void onDisable() {
        this.release();
    }
}