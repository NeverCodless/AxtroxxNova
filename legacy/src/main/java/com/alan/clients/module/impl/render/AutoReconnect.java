package com.alan.clients.module.impl.render;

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

/** 普通踢出后自动重连；封禁/权限/验证类提示不重试。 */
@ModuleInfo(aliases = {"AutoReconnect"}, description = "踢出后自动重连", category = Category.PLAYER)
public final class AutoReconnect extends Module {
    private final NumberValue delay = new NumberValue("Delay (ms)", this, 1500.0, 500.0, 10000.0, 100.0);
    private final NumberValue attempts = new NumberValue("Attempts", this, 3.0, 1.0, 10.0, 1.0);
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
        if (message.contains("ban") || message.contains("blacklist") || message.contains("whitelist")
                || message.contains("login") || message.contains("auth") || message.contains("verify")
                || message.contains("invalid session")) {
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