package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * LatencyAlerts，移植自 Raven：
 * 每秒读一次自己的延迟，超过阈值在聊天栏提示，带冷却避免刷屏。
 */
@ModuleInfo(aliases = {"LatencyAlerts - Raven"}, description = "高延迟提示（移植自 Raven）", category = Category.PLAYER)
public final class LatencyAlertsRaven extends Module {

    private final NumberValue threshold = new NumberValue("Ping", this, 200.0, 20.0, 1000.0, 10.0);
    private final NumberValue interval = new NumberValue("Interval", this, 3000.0, 500.0, 10000.0, 500.0);

    private long lastAlert;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.getNetHandler() == null) {
            return;
        }
        // 每秒采样一次足够，延迟不是逐 tick 变化的
        if (aEg.thePlayer.ticksExisted % 20 != 0) {
            return;
        }
        NetworkPlayerInfo info = aEg.getNetHandler().getPlayerInfo(aEg.thePlayer.getUniqueID());
        if (info == null) {
            return;
        }
        int ping = info.getResponseTime();
        if (ping < this.threshold.wo().intValue()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastAlert < this.interval.wo().longValue()) {
            return;
        }
        this.lastAlert = now;
        ChatUtil.b("§cLatency: §e" + ping + "ms");
    };

    @Override
    public void onEnable() {
        this.lastAlert = 0L;
    }

    @Override
    public void onDisable() {
        this.lastAlert = 0L;
    }
}
