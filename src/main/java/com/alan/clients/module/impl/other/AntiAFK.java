package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import net.minecraft.client.settings.GameSettings;

@ModuleInfo(aliases = "module.other.antiafk.name", description = "module.other.antiafk.description", category = Category.MOVEMENT)
public final class AntiAFK extends Module {
    private int lastInput;
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var1 -> {
        GameSettings gamesettings = aEg.gameSettings;
        if (gamesettings.keyBindJump.isPressed()
            || gamesettings.keyBindRight.isPressed()
            || gamesettings.keyBindForward.isPressed()
            || gamesettings.keyBindLeft.isPressed()
            || gamesettings.keyBindBack.isPressed()) {
            this.lastInput = 0;
        }

        this.lastInput++;
        if (this.lastInput >= 200) {
            if (aEg.thePlayer.ticksExisted % 5 == 0) {
                aEg.gameSettings.keyBindRight.setPressed(false);
                aEg.gameSettings.keyBindLeft.setPressed(false);
                aEg.gameSettings.keyBindJump.setPressed(false);
            }

            if (aEg.thePlayer.ticksExisted % 20 == 0) {
                if (aEg.thePlayer.ticksExisted % 40 == 0) {
                    aEg.gameSettings.keyBindRight.setPressed(true);
                } else {
                    aEg.gameSettings.keyBindLeft.setPressed(true);
                }
            }

            if (aEg.thePlayer.ticksExisted % 100 == 0) {
                aEg.gameSettings.keyBindJump.setPressed(true);
            }
        }
    };

    public AntiAFK() {
    }

    @Override
    public void onDisable() {
        // 模块会 setPressed(true) 模拟按键，关闭时必须释放，否则角色会一直自动走/跳
        this.lastInput = 0;
        if (aEg.gameSettings == null) {
            return;
        }
        for (net.minecraft.client.settings.KeyBinding key : new net.minecraft.client.settings.KeyBinding[]{
                aEg.gameSettings.keyBindForward, aEg.gameSettings.keyBindBack,
                aEg.gameSettings.keyBindLeft, aEg.gameSettings.keyBindRight,
                aEg.gameSettings.keyBindJump}) {
            if (key != null && !GameSettings.isKeyDown(key)) {
                key.setPressed(false);
            }
        }
    }
}
