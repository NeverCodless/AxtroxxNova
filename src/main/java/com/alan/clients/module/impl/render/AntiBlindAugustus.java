package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import net.minecraft.network.play.server.af;
import net.minecraft.potion.Potion;

/**
 * AntiBlind，移植自 Augustus：
 * 拦截服务端下发的失明效果包，避免屏幕被黑。
 */
@ModuleInfo(aliases = {"AntiBlind - Augustus"}, description = "反失明（移植自 Augustus）", category = Category.RENDER)
public final class AntiBlindAugustus extends Module {

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || !(event.getPacket() instanceof af)) {
            return;
        }
        if (((af) event.getPacket()).getEntityId() == aEg.thePlayer.getEntityId() && ((af) event.getPacket()).getEffectId() == Potion.blindness.id) {
            event.setCancelled(true);
        }
    };
}
