package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.network.play.server.c;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.s;
import net.minecraft.world.World;

/** 给服务端聊天加本地时间前缀；聊天组件只在主线程修改。 */
@ModuleInfo(aliases = {"ChatTimestamp"}, description = "聊天消息时间戳", category = Category.RENDER)
public final class ChatTimestamp extends Module {
    private static final DateTimeFormatter MINUTES = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter SECONDS = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final BooleanValue seconds = new BooleanValue("Seconds", this, false);
    private long generation;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !(event.getPacket() instanceof c)
                || ((c) (event.getPacket())).getType() == 2 || ((c) (event.getPacket())).getChatComponent() == null) {
            return;
        }
        final IChatComponent component = ((c) (event.getPacket())).getChatComponent();
        final World world = aEg.theWorld;
        final long taskGeneration = this.generation;
        final String timestamp = (this.seconds.wo() ? SECONDS : MINUTES).format(LocalTime.now());
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || this.generation != taskGeneration
                    || aEg.thePlayer == null || aEg.theWorld != world) {
                return;
            }
            s prefix = new s("§7[" + timestamp + "] ");
            ((c) (event.getPacket())).l(prefix.appendSibling(component));
            event.setPacket(((c) (event.getPacket())));
        });
    };

    @Override
    public void onEnable() {
        ++this.generation;
    }

    @Override
    public void onDisable() {
        ++this.generation;
    }
}