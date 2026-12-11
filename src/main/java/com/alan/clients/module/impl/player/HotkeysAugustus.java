package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.KeyboardInputEvent;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;

/**
 * Hotkeys，移植自 Augustus（适配版）：
 * 自定义“按键→聊天文本”宏。按下配置的键码即发送对应文本（如 /lobby、常用报点）。
 * 原版用动态条目列表（任意 N 条，带按键选择器），Nova 无动态设置与 KeybindValue，
 * 这里固定 3 个宏槽，键码用数字（0 表示未绑定）。同一键 500ms 内只触发一次，防连发。
 */
@ModuleInfo(aliases = {"Hotkeys - Augustus"}, description = "自定义按键聊天宏（移植自 Augustus）", category = Category.PLAYER)
public final class HotkeysAugustus extends Module {

    private final NumberValue key1 = new NumberValue("Key 1 (code)", this, 0.0, 0.0, 255.0, 1.0);
    private final StringValue text1 = new StringValue("Text 1", this, "");
    private final NumberValue key2 = new NumberValue("Key 2 (code)", this, 0.0, 0.0, 255.0, 1.0);
    private final StringValue text2 = new StringValue("Text 2", this, "");
    private final NumberValue key3 = new NumberValue("Key 3 (code)", this, 0.0, 0.0, 255.0, 1.0);
    private final StringValue text3 = new StringValue("Text 3", this, "");

    private final int[] lastKeys = {-1, -1, -1};
    private final long[] lastAts = new long[3];

    @EventLink
    public final Listener<KeyboardInputEvent> onKey = event -> {
        if (aEg.thePlayer == null || event.getGuiScreen() != null) {
            return;
        }
        int key = event.getKeyCode();
        if (key == 0) {
            return;
        }
        int slot = this.matchSlot(key);
        if (slot < 0) {
            return;
        }
        // 每个宏槽独立限流：同一键 500ms 内只触发一次（避免多键交替绕过）
        long now = System.currentTimeMillis();
        if (key == this.lastKeys[slot] && now - this.lastAts[slot] < 500L) {
            return;
        }
        String command = slot == 0 ? this.text1.wo() : slot == 1 ? this.text2.wo() : this.text3.wo();
        if (command == null || command.trim().isEmpty()) {
            return;
        }
        this.lastKeys[slot] = key;
        this.lastAts[slot] = now;
        aEg.thePlayer.sendChatMessage(command);
    };

    private int matchSlot(int key) {
        if (key == this.key1.wo().intValue()) {
            return 0;
        }
        if (key == this.key2.wo().intValue()) {
            return 1;
        }
        if (key == this.key3.wo().intValue()) {
            return 2;
        }
        return -1;
    }
}
