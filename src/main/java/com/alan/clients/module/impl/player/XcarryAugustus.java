package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import net.minecraft.network.play.client.q;

/**
 * Xcarry，移植自 Augustus：
 * 打开容器后关闭窗口包被拦截，保持 carry 状态。
 */
@ModuleInfo(aliases = {"Xcarry - Augustus"}, description = "拦截关窗包保持物品（移植自 Augustus）", category = Category.PLAYER)
public final class XcarryAugustus extends Module {

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (!(event.dq() instanceof q) || aEg.thePlayer == null
                || aEg.thePlayer.openContainer == null) {
            return;
        }
        event.setCancelled(true);
    };
}
