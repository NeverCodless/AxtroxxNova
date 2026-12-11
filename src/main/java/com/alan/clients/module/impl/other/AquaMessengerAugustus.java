package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.util.chat.ChatUtil;

/**
 * AquaMessenger，移植自 Augustus：
 * 启用后（首个有效 tick）在本地聊天发一次安全提示；参考用 10 秒计时器，实际效果为启用即提示。
 */
@ModuleInfo(aliases = {"AquaMessenger - Augustus"}, description = "聊天安全提示（移植自 Augustus）", category = Category.PLAYER)
public final class AquaMessengerAugustus extends Module {

    private boolean pending;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (!this.pending) {
            return;
        }
        if (aEg.thePlayer == null || aEg.getSession() == null
                || aEg.getSession().getUsername() == null || aEg.getSession().getUsername().isEmpty()) {
            return;
        }
        this.pending = false;
        ChatUtil.b("Attention: chat messages are unsecure!");
    };

    @Override
    public void onEnable() {
        this.pending = true;
    }

    @Override
    public void onDisable() {
        this.pending = false;
    }
}
