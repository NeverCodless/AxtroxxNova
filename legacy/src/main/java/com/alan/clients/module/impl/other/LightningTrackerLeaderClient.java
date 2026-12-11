package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.server.S2CPacketSpawnGlobalEntity;

/**
 * LightningTracker，移植自 LeaderClient：
 * 收到全局实体生成包（雷击）时，算出坐标、距离和八方向，打到客户端聊天栏。
 * 加了一个范围限制，避免雷暴天气全图刷屏。
 */
@ModuleInfo(aliases = {"LightningTracker - LeaderClient"}, description = "雷击坐标提示（移植自 LeaderClient）", category = Category.PLAYER)
public final class LightningTrackerLeaderClient extends Module {

    private final NumberValue range = new NumberValue("Range", this, 128.0, 8.0, 512.0, 8.0);

    @EventLink
    public final Listener<PacketReceiveEvent> onReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.getPacket() instanceof S2CPacketSpawnGlobalEntity)) {
            return;
        }
        S2CPacketSpawnGlobalEntity packet = (S2CPacketSpawnGlobalEntity) event.getPacket();
        // 1 = 闪电，其它全局实体（如闪电外的特殊实体）不处理
        if (packet.func_149053_g() != 1) {
            return;
        }
        double x = packet.func_149051_d() / 32.0;
        double y = packet.func_149050_e() / 32.0;
        double z = packet.func_149049_f() / 32.0;
        double distance = aEg.thePlayer.getDistance(x, y, z);
        if (distance > this.range.wo().doubleValue()) {
            return;
        }
        ChatUtil.b("Lightning X: %d Y: %d Z: %d D: %d %s",
                (int) x, (int) y, (int) z, (int) distance, direction(x, z));
    };

    /** 按 X/Z 差值判断八方向，阈值与原版 LeaderClient 一致。 */
    private static String direction(double x, double z) {
        double playerX = aEg.thePlayer.posX;
        double playerZ = aEg.thePlayer.posZ;
        double threshold = Math.sqrt(2.0) - 1.0;
        double xDiff = x - playerX;
        double zDiff = z - playerZ;
        if (Math.abs(xDiff) > Math.abs(zDiff)) {
            if (Math.abs(zDiff / xDiff) <= threshold) {
                return xDiff > 0.0 ? "E" : "W";
            }
            if (xDiff > 0.0) {
                return zDiff > 0.0 ? "SE" : "NE";
            }
            return zDiff > 0.0 ? "SW" : "NW";
        }
        if (Math.abs(zDiff) > 0.0) {
            if (Math.abs(xDiff / zDiff) <= threshold) {
                return zDiff > 0.0 ? "S" : "N";
            }
            if (zDiff > 0.0) {
                return xDiff > 0.0 ? "SE" : "SW";
            }
            return xDiff > 0.0 ? "NE" : "NW";
        }
        return "?";
    }
}
