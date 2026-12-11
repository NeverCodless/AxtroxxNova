package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

/**
 * Fixes，移植自 Augustus：
 * - MemoryFix：进入世界（地形加载）时若堆占用超过 50%，主动触发 GC 缓解卡顿。
 * - 记录上次服务器传送时间，供 IntaveBlocking 类逻辑判定“刚被传送”。
 * 仅保留有真实钩子的功能，避免出现无效开关。
 */
@ModuleInfo(aliases = {"Fixes - Augustus"}, description = "内存修复与传送追踪（移植自 Augustus）", category = Category.PLAYER)
public final class FixesAugustus extends Module {

    private final BooleanValue memoryFix = new BooleanValue("Memory Fix", this, true);
    private volatile long lastTeleportTime = 0L;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            this.lastTeleportTime = System.currentTimeMillis();
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        if (!this.memoryFix.wo()) {
            return;
        }
        Runtime runtime = Runtime.getRuntime();
        long max = runtime.maxMemory();
        if (max <= 0L) {
            return;
        }
        long used = runtime.totalMemory() - runtime.freeMemory();
        if (used * 100L / max > 50L) {
            System.gc();
        }
    };

    public boolean isMemoryFixEnabled() {
        return this.isEnabled() && this.memoryFix.wo();
    }

    public boolean shouldApplyIntaveBlockingFix() {
        return this.isEnabled() && System.currentTimeMillis() - this.lastTeleportTime < 500L;
    }
}