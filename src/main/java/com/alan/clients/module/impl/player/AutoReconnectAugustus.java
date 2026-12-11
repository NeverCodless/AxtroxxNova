package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.ServerJoinEvent;
import com.alan.clients.newevent.impl.other.ServerKickEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.ui.menu.impl.main.MainMenu;
import com.alan.clients.value.impl.NumberValue;
import java.util.Locale;
import net.minecraft.client.gui.GuiDisconnected;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.client.multiplayer.ServerData;

/**
 * AutoReconnect，移植自 Augustus：
 * 被踢出后自动重连；保留封禁/白名单/认证类消息过滤。
 * 与内置 AutoReconnect 基本同名但独立注册（Augustus 变体）。
 */
@ModuleInfo(aliases = {"AutoReconnect - Augustus"}, description = "自动重连（移植自 Augustus）", category = Category.PLAYER)
public final class AutoReconnectAugustus extends Module {

    private final NumberValue delay = new NumberValue("Delay (ms)", this, 5000.0, 500.0, 30000.0, 100.0);
    private final NumberValue attempts = new NumberValue("Attempts", this, 5.0, 1.0, 10.0, 1.0);

    private boolean pending;
    private long reconnectAt;
    private int attemptCount;
    private ServerData serverData;

    @EventLink
    public final Listener<ServerKickEvent> onServerKick = event -> {
        if (aEg.getCurrentServerData() == null || event.getMessage() == null
                || this.attemptCount >= this.attempts.wo().intValue()) {
            return;
        }
        String message = String.join(" ", event.getMessage()).toLowerCase(Locale.ROOT);
        if (message.contains("ban") || message.contains("blacklist")
                || message.contains("auth") || message.contains("verify")
                || message.contains("invalid session") || message.contains("logged in")) {
            return;
        }
        this.serverData = aEg.getCurrentServerData();
        this.pending = true;
        this.reconnectAt = System.currentTimeMillis() + this.delay.wo().longValue();
        ++this.attemptCount;
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (!this.pending || System.currentTimeMillis() < this.reconnectAt
                || aEg.currentScreen == null || !(aEg.currentScreen instanceof GuiDisconnected)
                || this.serverData == null) {
            return;
        }
        this.pending = false;
        aEg.displayGuiScreen(new GuiConnecting(new MainMenu(), aEg, this.serverData));
    };

    @EventLink
    public final Listener<ServerJoinEvent> onServerJoin = event -> {
        this.pending = false;
        this.attemptCount = 0;
    };

    @Override
    public void onDisable() {
        this.pending = false;
        this.attemptCount = 0;
        this.serverData = null;
    }
}
