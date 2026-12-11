package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import org.lwjgl.input.Keyboard;

/**
 * ExtraControls，移植自 Evergreen：
 * 按 LAlt 丢弃当前手持物品的整组。Evergreen 注册的是自定义 KeyBinding，
 * 本项目不自建按键注册体系，改为轮询 LAlt 并做按下沿检测，效果等价。
 * 界面打开时不响应，避免聊天里按 Option 把物品丢掉。
 */
@ModuleInfo(aliases = {"ExtraControls - Evergreen"}, description = "LAlt 丢弃整组物品（移植自 Evergreen）", category = Category.PLAYER)
public final class ExtraControlsEvergreen extends Module {

    private boolean pressed;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!Keyboard.isKeyDown(Keyboard.KEY_LMENU)) {
            this.pressed = false;
            return;
        }
        if (this.pressed) {
            return;
        }
        this.pressed = true;
        if (aEg.currentScreen != null) {
            return;
        }
        aEg.thePlayer.dropOneItem(true);
    };

    @Override
    public void onDisable() {
        this.pressed = false;
    }
}