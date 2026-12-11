package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.StringValue;
import net.minecraft.network.play.client.C01PacketChatMessage;

/**
 * ChatSuffix，移植自 Augustus：
 * 给发出的聊天消息追加一个后缀（常见于客户端水印）。可选跳过以 '/' 开头的命令。
 * 通过替换 C01PacketChatMessage 实现，不回发额外包。
 */
@ModuleInfo(aliases = {"ChatSuffix - Augustus"}, description = "聊天消息追加后缀（移植自 Augustus）", category = Category.PLAYER)
public final class ChatSuffixAugustus extends Module {

    private final StringValue suffix = new StringValue("Suffix", this, "");
    private final BooleanValue notOnCommands = new BooleanValue("Not On Commands", this, true);

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (!(event.dq() instanceof C01PacketChatMessage)) {
            return;
        }
        String text = ((C01PacketChatMessage) event.dq()).getMessage();
        if (text == null) {
            return;
        }
        String suf = this.suffix.wo();
        if (suf == null || suf.isEmpty()) {
            return;
        }
        if (this.notOnCommands.wo() && text.startsWith("/")) {
            return;
        }
        event.setPacket(new C01PacketChatMessage(text + " " + suf));
    };
}