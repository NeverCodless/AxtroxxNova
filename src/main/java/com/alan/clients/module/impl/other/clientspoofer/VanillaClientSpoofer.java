package com.alan.clients.module.impl.other.clientspoofer;

import com.alan.clients.module.impl.other.ClientSpoofer;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.StringValue;
import io.netty.buffer.Unpooled;
import net.minecraft.network.PacketBuffer;
import net.minecraft.network.play.client.C17PacketCustomPayload;

/**
 * VanillaClientSpoofer：只改写 MC|Brand，不拦截其他自定义频道。
 * 相比 LabyMod 模式不会误伤插件/模组的自定义载荷。
 */
public final class VanillaClientSpoofer extends Mode<ClientSpoofer> {
    private final StringValue brand = new StringValue("Brand", this, "vanilla");

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null || !(event.dq() instanceof C17PacketCustomPayload)
                || !"MC|Brand".equals(((C17PacketCustomPayload) (event.dq())).getChannelName())) {
            return;
        }
        event.setCancelled();
        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        buffer.writeString(this.brand.wo());
        PacketUtil.sendNoEvent(new C17PacketCustomPayload("MC|Brand", buffer));
    };

    public VanillaClientSpoofer(String name, ClientSpoofer parent) {
        super(name, parent);
    }
}