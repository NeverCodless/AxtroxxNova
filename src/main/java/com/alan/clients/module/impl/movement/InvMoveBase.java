package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

/**
 * InvMove 公用底座：GUI 打开时继续响应移动按键。
 * 原理是每 tick 用物理按键状态覆盖 KeyBinding.pressed，原版在开界面时会清空这些状态。
 * Normal = WASD + 跳；Movement = 仅 WASD；Grim = 额外接管潜行与疾跑键。
 */
public abstract class InvMoveBase extends Module {

    protected ModeValue mode;
    protected BooleanValue jump;
    protected BooleanValue sneak;
    protected BooleanValue sprint;

    protected InvMoveBase(String defaultMode, boolean jumpDefault, boolean sneakDefault, boolean sprintDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Normal")).add(new SubMode("Movement")).add(new SubMode("Grim"))
                .setDefault(defaultMode);
        this.jump = new BooleanValue("Jump", this, jumpDefault);
        this.sneak = new BooleanValue("Sneak", this, sneakDefault);
        this.sprint = new BooleanValue("Sprint", this, sprintDefault);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.currentScreen == null
                || aEg.currentScreen instanceof GuiChat
                || aEg.currentScreen == this.getStandardClickGUI()) {
            return;
        }
        String current = this.mode.wo().getName();
        boolean movementOnly = "Movement".equals(current);
        boolean grim = "Grim".equals(current);

        press(aEg.gameSettings.keyBindForward);
        press(aEg.gameSettings.keyBindBack);
        press(aEg.gameSettings.keyBindLeft);
        press(aEg.gameSettings.keyBindRight);

        if (!movementOnly && this.jump.wo()) {
            press(aEg.gameSettings.keyBindJump);
        }
        if (!movementOnly && this.sneak.wo()) {
            press(aEg.gameSettings.keyBindSneak);
        }
        if ((grim || this.sprint.wo()) && !movementOnly) {
            aEg.gameSettings.cgG.setPressed(GameSettings.isKeyDown(aEg.gameSettings.cgG));
        }
    };

    private static void press(KeyBinding binding) {
        binding.setPressed(GameSettings.isKeyDown(binding));
    }
}
