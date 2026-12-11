package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.network.play.server.c;

/**
 * FriendFinder，移植自 Augustus：
 * 在 tab 列表中自动向尚未加好友的干净 ID 玩家发送 /friend add（带冷却，逐个添加），
 * 可选隐藏含 "Friends/friends/Freunde" 的系统提示。
 */
@ModuleInfo(aliases = {"FriendFinder - Augustus"}, description = "自动添加好友（移植自 Augustus）", category = Category.PLAYER)
public final class FriendFinderAugustus extends Module {

    private final NumberValue inviteDelay = new NumberValue("Invite Delay (ms)", this, 1000.0, 0.0, 10000.0, 50.0);
    private final BooleanValue hideFriendMessage = new BooleanValue("Hide Friend Message", this, true);

    private final List<String> invited = new ArrayList<>();
    private long lastInvite;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.getNetHandler() == null) {
            return;
        }
        java.util.Collection<NetworkPlayerInfo> infos = aEg.getNetHandler().getPlayerInfoMap();
        if (infos == null || infos.size() <= 1) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastInvite < this.inviteDelay.wo().longValue()) {
            return;
        }
        String self = aEg.thePlayer.getName();
        for (NetworkPlayerInfo info : infos) {
            if (info == null || info.getGameProfile() == null) {
                continue;
            }
            String name = info.getGameProfile().getName();
            if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) {
                continue;
            }
            if (name.equals(self) || FriendManager.isFriend(name) || this.invited.contains(name)) {
                continue;
            }
            aEg.thePlayer.sendChatMessage("/friend add " + name);
            this.invited.add(name);
            this.lastInvite = now;
            break;
        }
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!this.hideFriendMessage.wo() || !(event.getPacket() instanceof c)) {
            return;
        }
        c packet = (c) event.getPacket();
        if (packet.getChatComponent() == null) {
            return;
        }
        String text = packet.getChatComponent().getUnformattedText();
        if (text.contains("Friends") || text.contains("friends") || text.contains("Freunde")) {
            event.setCancelled();
        }
    };

    @Override
    public void onDisable() {
        this.invited.clear();
    }
}