package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.server.S3FPacketCustomPayload;

/**
 * AntiFML 公用底座：拦截服务端下发的 FML 模组握手包，减少被模组列表探针标记的概率。
 * Handshake 只拦 FML|HS、FML|MP 这类握手；All 连注册表广播一起拦。
 */
public abstract class AntiFMLBase extends Module {

    protected ModeValue mode;

    protected AntiFMLBase(String defaultMode) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Handshake")).add(new SubMode("All"))
                .setDefault(defaultMode);
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!(event.getPacket() instanceof S3FPacketCustomPayload)) {
            return;
        }
        String channel = ((S3FPacketCustomPayload) (event.getPacket())).getChannelName();
        if (channel == null) {
            return;
        }
        boolean cancel = "All".equals(this.mode.wo().getName())
                ? channel.startsWith("FML")
                : channel.startsWith("FML|HS") || channel.startsWith("FML|MP");
        if (cancel) {
            event.setCancelled(true);
        }
    };
}
