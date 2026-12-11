package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.Packet;

/**
 * ViewPackets，移植自 Raven：
 * 把收发包的类名打到聊天栏，排查模块有没有发错包用。
 * 每秒最多打印 20 条，防止 C03 刷屏把聊天栏冲掉。
 */
@ModuleInfo(aliases = {"ViewPackets - Raven"}, description = "收发包日志（移植自 Raven）", category = Category.PLAYER)
public final class ViewPacketsRaven extends Module {

    private static final int MAX_PER_SECOND = 20;

    private final BooleanValue sent = new BooleanValue("Sent", this, false);
    private final BooleanValue received = new BooleanValue("Received", this, false);

    private long lastSecond = -1L;
    private int count;

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.sent.wo()) {
            this.log("Sent", event.dq());
        }
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.received.wo()) {
            this.log("Received", event.getPacket());
        }
    };

    private void log(String direction, Packet<?> packet) {
        if (packet == null) {
            return;
        }
        long now = System.currentTimeMillis();
        long second = now / 1000L;
        if (second != this.lastSecond) {
            this.lastSecond = second;
            this.count = 0;
        }
        if (this.count++ >= MAX_PER_SECOND) {
            return;
        }
        ChatUtil.d("§7[" + direction + "] §b" + packet.getClass().getSimpleName());
    }

    @Override
    public void onEnable() {
        this.lastSecond = -1L;
        this.count = 0;
    }
}
