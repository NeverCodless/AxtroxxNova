package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.play.server.S45PacketTitle;
import net.minecraft.network.play.server.bd;
import net.minecraft.network.play.server.c;

/**
 * AntiStrike，移植自 Augustus：
 * 屏蔽服务器在聊天/标题/告示牌里注入的广告（服务器名、IP、推广文字）。
 * 聊天类型 2 为动作栏/system 提示；可保留玩家聊天。
 */
@ModuleInfo(aliases = {"AntiStrike - Augustus"}, description = "屏蔽服务器刷屏广告（移植自 Augustus）", category = Category.RENDER)
public final class AntiStrikeAugustus extends Module {

    private final BooleanValue hideChat = new BooleanValue("Hide Chat", this, true);
    private final BooleanValue hideTitle = new BooleanValue("Hide Title", this, true);
    private final BooleanValue hideSigns = new BooleanValue("Hide Signs", this, false);
    private final BooleanValue keepPlayerChat = new BooleanValue("Keep Player Chat", this, true);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (event.getPacket() instanceof S45PacketTitle) {
            if (this.hideTitle.wo()) {
                event.setCancelled();
            }
            return;
        }
        if (event.getPacket() instanceof bd) {
            if (this.hideSigns.wo()) {
                event.setCancelled();
            }
            return;
        }
        if (event.getPacket() instanceof c) {
            if (!this.hideChat.wo()) {
                return;
            }
            c chat = (c) event.getPacket();
            if (!this.keepPlayerChat.wo() || chat.getType() == 2) {
                event.setCancelled();
            }
        }
    };
}