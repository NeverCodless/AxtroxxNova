package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import java.util.Map;
import net.minecraft.network.play.server.S37PacketStatistics;
import net.minecraft.stats.StatBase;

/**
 * AntiAchievement：从统计包中移除成就项，保留普通统计更新。
 * 比直接取消整个 S37 更安全，不会影响服务器发送的其他统计数据。
 */
@ModuleInfo(aliases = {"AntiAchievement"}, description = "屏蔽成就提示（OpenAugustus 参考）", category = Category.PLAYER)
public final class AntiAchievement extends Module {
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || !(event.getPacket() instanceof S37PacketStatistics)) {
            return;
        }
        Map<StatBase, Integer> values = ((S37PacketStatistics) (event.getPacket())).func_148974_c();
        if (values == null) {
            return;
        }
        try {
            values.entrySet().removeIf(entry -> entry.getKey() != null && entry.getKey().isAchievement());
        } catch (UnsupportedOperationException ignored) {
            // 极端服务端可能传不可变 Map；保持原包，不影响游戏
        }
    };
}