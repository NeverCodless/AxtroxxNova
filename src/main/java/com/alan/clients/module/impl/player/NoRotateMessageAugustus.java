package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.chat.ChatUtil;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * NoRotateMessage，移植自 Augustus：
 * 服务器强制拉回/改变视角（S08）时在聊天栏提示，便于察觉反作弊 setbacks。
 * 仅在客户端本地提示，不修改任何数据包。
 */
@ModuleInfo(aliases = {"NoRotateMessage - Augustus"}, description = "服务器拉回视角时提示（移植自 Augustus）", category = Category.PLAYER)
public final class NoRotateMessageAugustus extends Module {

    private long lastNotify;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            long now = System.currentTimeMillis();
            if (now - this.lastNotify < 1000L) {
                return;
            }
            this.lastNotify = now;
            ChatUtil.b("Server rotated/teleported you (setback).");
        }
    };
}