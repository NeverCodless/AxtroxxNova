package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiGameOver;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import org.lwjgl.input.Keyboard;

/**
 * GuiMove，移植自 Augustus Basic 模式：
 * 在背包/容器/死亡界面按住物理移动键时保持移动；聊天/ClickGUI 不接管。
 */
@ModuleInfo(aliases = {"GuiMove - Augustus"}, description = "GUI 内移动（移植自 Augustus）", category = Category.PLAYER)
public final class GuiMoveAugustus extends Module {

    private final BooleanValue inventory = new BooleanValue("Inventory", this, true);
    private final BooleanValue container = new BooleanValue("Container", this, true);
    private final BooleanValue deathScreen = new BooleanValue("Death screen", this, true);
    private final BooleanValue otherScreens = new BooleanValue("Other screens", this, false);
    private final BooleanValue jump = new BooleanValue("Jump", this, false);
    private final BooleanValue sneak = new BooleanValue("Sneak", this, false);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null || !this.allows(aEg.currentScreen)) {
            return;
        }
        this.press(aEg.gameSettings.keyBindForward);
        this.press(aEg.gameSettings.keyBindBack);
        this.press(aEg.gameSettings.keyBindLeft);
        this.press(aEg.gameSettings.keyBindRight);
        this.press(aEg.gameSettings.cgG);
        if (this.jump.wo()) {
            this.press(aEg.gameSettings.keyBindJump);
        }
        if (this.sneak.wo()) {
            this.press(aEg.gameSettings.keyBindSneak);
        }
    };

    private boolean allows(GuiScreen screen) {
        if (screen == null || screen instanceof GuiChat || screen.getClass().getName().contains("ClickGui")) {
            return false;
        }
        if (screen instanceof GuiInventory) {
            return this.inventory.wo();
        }
        if (screen instanceof GuiContainer) {
            return this.container.wo();
        }
        if (screen instanceof GuiGameOver) {
            return this.deathScreen.wo();
        }
        return this.otherScreens.wo();
    }

    private void press(KeyBinding binding) {
        int code = binding.getKeyCode();
        if (code > 0 && code < 256) {
            KeyBinding.setKeyBindState(code, Keyboard.isKeyDown(code));
        }
    }

    private void release(KeyBinding binding) {
        int code = binding.getKeyCode();
        if (code > 0 && code < 256) {
            KeyBinding.setKeyBindState(code, GameSettings.isKeyDown(binding));
        }
    }

    @Override
    public void onDisable() {
        if (aEg.gameSettings == null) {
            return;
        }
        this.release(aEg.gameSettings.keyBindForward);
        this.release(aEg.gameSettings.keyBindBack);
        this.release(aEg.gameSettings.keyBindLeft);
        this.release(aEg.gameSettings.keyBindRight);
        this.release(aEg.gameSettings.keyBindJump);
        this.release(aEg.gameSettings.keyBindSneak);
        this.release(aEg.gameSettings.cgG);
    }
}
