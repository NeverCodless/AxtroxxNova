package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/**
 * SaveMoveKey，移植自 MoonLight：
 * 原版打开任意界面时会强制松开移动键，关掉界面后如果物理键还按着，
 * 这里补一次 KeyBinding 状态，避免人物站住不动。
 * 只恢复 WASD 与潜行；Sprint 在混淆 jar 里字段名不可读，不做猜测。
 */
@ModuleInfo(aliases = {"SaveMoveKey - MoonLight"}, description = "关闭界面后恢复移动按键（移植自 MoonLight）", category = Category.MOVEMENT)
public final class SaveMoveKeyMoonLight extends Module {

    private boolean screenWasOpen;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.currentScreen != null) {
            this.screenWasOpen = true;
            return;
        }
        if (!this.screenWasOpen) {
            return;
        }
        this.screenWasOpen = false;
        this.restore(aEg.gameSettings.keyBindForward);
        this.restore(aEg.gameSettings.keyBindBack);
        this.restore(aEg.gameSettings.keyBindLeft);
        this.restore(aEg.gameSettings.keyBindRight);
        this.restore(aEg.gameSettings.keyBindSneak);
    };

    private void restore(KeyBinding binding) {
        KeyBinding.setKeyBindState(binding.getKeyCode(), Keyboard.isKeyDown(binding.getKeyCode()));
    }

    @Override
    public void onDisable() {
        this.screenWasOpen = false;
    }
}
