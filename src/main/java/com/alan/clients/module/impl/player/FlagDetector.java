package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.chat.ChatUtil;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * FlagDetector，移植自 Myau：
 * 收到 S08 位置/视角包时在聊天栏提示服务器拉回。
 * 增加一个可选的“过滤大传送”，避免进服/传送时误报。
 */
@ModuleInfo(aliases = {"FlagDetector"}, description = "服务器拉回检测（移植自 Myau）", category = Category.PLAYER)
public final class FlagDetector extends Module {

    private final BooleanValue filterTeleports = new BooleanValue("Filter Teleports", this, true);
    private final NumberValue maxDistance = new NumberValue("Max Distance", this, 8.0, 1.0, 64.0, 1.0);
    private long lastAlert;
    private volatile double pendingDistance = -1.0;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacket = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.getPacket() instanceof S08PacketPlayerPosLook)) {
            return;
        }
        double dx = ((S08PacketPlayerPosLook) (event.getPacket())).getX() - aEg.thePlayer.posX;
        double dy = ((S08PacketPlayerPosLook) (event.getPacket())).getY() - aEg.thePlayer.posY;
        double dz = ((S08PacketPlayerPosLook) (event.getPacket())).getZ() - aEg.thePlayer.posZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (this.filterTeleports.wo() && distance > this.maxDistance.wo().doubleValue()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastAlert < 1000L) {
            return;
        }
        this.lastAlert = now;
        // 包在 Netty 线程到达，聊天消息留到主线程发
        this.pendingDistance = distance;
    };

    @EventLink
    public final Listener<com.alan.clients.newevent.impl.motion.PreUpdateEvent> onUpdate = event -> {
        double distance = this.pendingDistance;
        if (distance < 0.0) {
            return;
        }
        this.pendingDistance = -1.0;
        ChatUtil.b("FlagDetector: server lagback " + String.format("%.1f", distance) + "m");
    };

    @Override
    public void onEnable() {
        this.lastAlert = 0L;
    }
}
