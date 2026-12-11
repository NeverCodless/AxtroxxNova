package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.settings.GameSettings;

/**
 * AutoWalk，移植自 Myau/Komorebi：
 * 开启期间持续按住前进/跳跃键；关闭时按物理按键状态还原，避免卡住前进。
 */
@ModuleInfo(aliases = {"AutoWalk"}, description = "自动前进/跳跃（移植自 Myau）", category = Category.MOVEMENT)
public final class AutoWalk extends Module {

    private final BooleanValue autoWalk = new BooleanValue("AutoWalk", this, true);
    private final BooleanValue autoJump = new BooleanValue("AutoJump", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null) {
            return;
        }
        if (this.autoWalk.wo()) {
            aEg.gameSettings.keyBindForward.setPressed(true);
        } else if (!GameSettings.isKeyDown(aEg.gameSettings.keyBindForward)) {
            // 模块还开着但把 AutoWalk 关掉时，必须解除上一 tick 模拟的按下状态
            aEg.gameSettings.keyBindForward.setPressed(false);
        }
        if (this.autoJump.wo()) {
            aEg.gameSettings.keyBindJump.setPressed(true);
        } else if (!GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)) {
            aEg.gameSettings.keyBindJump.setPressed(false);
        }
    };

    @Override
    public void onDisable() {
        if (aEg.gameSettings == null) {
            return;
        }
        if (!GameSettings.isKeyDown(aEg.gameSettings.keyBindForward)) {
            aEg.gameSettings.keyBindForward.setPressed(false);
        }
        if (!GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)) {
            aEg.gameSettings.keyBindJump.setPressed(false);
        }
    }
}
