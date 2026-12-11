package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.gui.GuiScreenBook;
import net.minecraft.client.gui.inventory.GuiEditSign;
import net.minecraft.network.play.server.S3FPacketCustomPayload;

/**
 * NoBooks，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 拦截服务端强制开书包（MC|BOpen），可选同时关掉可写书/告示牌编辑界面。
 * 本项目没有 ScreenEvent，用 PreUpdate 检查 currentScreen 替代。
 */
@ModuleInfo(aliases = {"NoBooks - FDPClient"}, description = "屏蔽强制开书（移植自 FDPClient）", category = Category.PLAYER)
public final class NoBooksFDPClient extends Module {

    private final BooleanValue blockWritable = new BooleanValue("Block Writable", this, false);

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (event.getPacket() instanceof S3FPacketCustomPayload
                && "MC|BOpen".equals(((S3FPacketCustomPayload) (event.getPacket())).getChannelName())) {
            event.setCancelled(true);
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.blockWritable.wo() || aEg.currentScreen == null) {
            return;
        }
        if (aEg.currentScreen instanceof GuiScreenBook || aEg.currentScreen instanceof GuiEditSign) {
            aEg.displayGuiScreen(null);
        }
    };
}