package com.alan.clients.util.chat;

import com.alan.clients.Client;
import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.localization.Localization;
import com.alan.clients.util.packet.PacketUtil;
import lombok.Generated;
import net.minecraft.network.play.client.C01PacketChatMessage;
import net.minecraft.util.s;

public final class ChatUtil implements InstanceAccess {
    public static void b(Object var0, Object... var1) {
        print(var0, var1, true);
    }

    public static void c(Object var0, Object... var1) {
    }

    public static void d(Object var0, Object... var1) {
        print(var0, var1, false);
    }

    public static void send(Object var0) {
        if (aEg.thePlayer != null) {
            PacketUtil.send(new C01PacketChatMessage(var0.toString()));
        }
    }

    public static String getPrefix() {
        return Client.b + " » ";
    }

    /**
     * 统一的聊天出口。
     * 包事件（PacketReceiveEvent / PacketSendEvent）在 Netty 线程派发，
     * 直接 addChatMessage 会和渲染线程同时改 GuiNewChat 的列表；
     * 所以非主线程一律转交 addScheduledTask，格式化和本地化也一起放到主线程做。
     */
    private static void print(Object message, Object[] args, boolean withPrefix) {
        if (aEg == null || message == null) {
            return;
        }
        Runnable task = () -> {
            try {
                String text = args != null && args.length != 0
                        ? String.format(Localization.ce(message.toString()), args)
                        : Localization.ce(message.toString());
                aEg.thePlayer.addChatMessage(new s(withPrefix ? getPrefix() + text : text));
            } catch (Exception ignored) {
                // 格式串写错不该把游戏搞崩
            }
        };
        if (aEg.isCallingFromMinecraftThread()) {
            task.run();
        } else {
            aEg.addScheduledTask(task);
        }
    }

    @Generated
    private ChatUtil() {
        throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
    }
}
