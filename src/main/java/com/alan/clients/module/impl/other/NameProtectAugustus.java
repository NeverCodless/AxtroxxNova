package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.StringValue;
import net.minecraft.network.play.server.c;

/**
 * NameProtect，移植自 Augustus：
 * 把收到的聊天里出现的本机玩家名替换成自定义别名，便于录屏/截图时隐藏身份。
 * 仅客户端处理：拦截原聊天并用别名重新显示，不修改上送服务器的任何数据。
 */
@ModuleInfo(aliases = {"NameProtect - Augustus"}, description = "聊天中隐藏自己的名字（移植自 Augustus）", category = Category.PLAYER)
public final class NameProtectAugustus extends Module {

    private final StringValue alias = new StringValue("Alias", this, "You");

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !(event.getPacket() instanceof c)) {
            return;
        }
        c packet = (c) event.getPacket();
        if (packet.getType() == 2 || packet.getChatComponent() == null) {
            return;
        }
        String text = packet.getChatComponent().getUnformattedText();
        String name = aEg.thePlayer.getName();
        String repl = this.alias.wo();
        if (text.isEmpty() || name == null || name.isEmpty() || repl == null || repl.isEmpty()
                || !text.contains(name)) {
            return;
        }
        event.setCancelled();
        ChatUtil.b(text.replace(name, repl));
    };
}