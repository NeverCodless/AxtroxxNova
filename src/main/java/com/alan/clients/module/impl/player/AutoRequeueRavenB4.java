package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.event.ClickEvent;
import net.minecraft.network.play.server.c;
import net.minecraft.util.IChatComponent;

/**
 * AutoRequeue，移植自 RavenB4：
 * 服务端发送带 RUN_COMMAND 的“Want to play again?”时，延迟后自动执行该命令。
 */
@ModuleInfo(aliases = {"AutoRequeue - RavenB4"}, description = "自动重开（移植自 RavenB4）", category = Category.PLAYER)
public final class AutoRequeueRavenB4 extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 1.0, 0.1, 5.0, 0.1);

    private volatile String command;
    private volatile long executeAt;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || !(event.getPacket() instanceof c)) {
            return;
        }
        c packet = (c) event.getPacket();
        if (packet.isChat() || !packet.getChatComponent().getUnformattedText().contains("Want to play again?")) {
            return;
        }
        for (IChatComponent sibling : packet.getChatComponent().getSiblings()) {
            ClickEvent click = sibling.getChatStyle().getChatClickEvent();
            if (click != null && click.getAction() == ClickEvent.Action.RUN_COMMAND) {
                final String cmd = click.getValue();
                // command/executeAt 在主线程(PreUpdate)读写；回主线程入队，避免与 Netty 线程竞态
                MainThreadUtil.run(() -> {
                    this.command = cmd;
                    this.executeAt = System.currentTimeMillis() + (long) (this.delay.wo().doubleValue() * 1000.0);
                });
                return;
            }
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.command == null || aEg.thePlayer == null || System.currentTimeMillis() < this.executeAt) {
            return;
        }
        aEg.thePlayer.sendChatMessage(this.command);
        this.command = null;
        this.toggle();
    };

    @Override
    public void onDisable() {
        this.command = null;
        this.executeAt = 0L;
    }
}
