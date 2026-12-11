package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import net.minecraft.util.IChatComponent;

/**
 * AntiObfuscate，移植自 Myau：
 * 去掉聊天里用 §k 做的乱码字符，服主用来藏关键词/防举报的那套在这失效。
 * 直接改组件原文，和 NickHider 一样不影响点击/悬停事件。
 */
@ModuleInfo(aliases = {"AntiObfuscate"}, description = "去除聊天乱码（移植自 Myau）", category = Category.RENDER)
public final class AntiObfuscate extends Module {

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!(event.getPacket() instanceof net.minecraft.network.play.server.c)) {
            return;
        }
        IChatComponent component = ((net.minecraft.network.play.server.c) (event.getPacket())).getChatComponent();
        if (component != null) {
            this.strip(component);
        }
    };

    private void strip(IChatComponent component) {
        if (component instanceof net.minecraft.util.s && ((net.minecraft.util.s) (component)).XS != null) {
            if (((net.minecraft.util.s) (component)).XS.contains("§k")) {
                ((net.minecraft.util.s) (component)).XS = ((net.minecraft.util.s) (component)).XS.replace("§k", "");
            }
            if (((net.minecraft.util.s) (component)).XS.contains("§K")) {
                ((net.minecraft.util.s) (component)).XS = ((net.minecraft.util.s) (component)).XS.replace("§K", "");
            }
        }
        for (IChatComponent sibling : component.getSiblings()) {
            if (sibling != null) {
                this.strip(sibling);
            }
        }
    }
}
