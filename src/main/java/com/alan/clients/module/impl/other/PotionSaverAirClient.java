package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * PotionSaver，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 站定且未用物品时取消静止的 C03 移动包，减缓药水计时。
 * 与本项目 PotionExtender（删效果延时长）机制不同，不重叠。
 * 只在「不旋转 且 (不移动 或 坐标与上 tick 完全一致)」时取消，避免影响正常移动/视角。
 */
@ModuleInfo(aliases = {"PotionSaver - AirClient"}, description = "站定取消移动包省药水（移植自 AirClient）", category = Category.PLAYER)
public final class PotionSaverAirClient extends Module {

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!(event.dq() instanceof C03PacketPlayer)) {
            return;
        }
        if (aEg.thePlayer.isUsingItem() || ((C03PacketPlayer) (event.dq())).isRotating()) {
            return;
        }
        boolean stationary = !((C03PacketPlayer) (event.dq())).isMoving()
                || (((C03PacketPlayer) (event.dq())).getX() == aEg.thePlayer.lastTickPosX
                && ((C03PacketPlayer) (event.dq())).getY() == aEg.thePlayer.lastTickPosY
                && ((C03PacketPlayer) (event.dq())).getZ() == aEg.thePlayer.lastTickPosZ);
        // 仅当着地状态与当前一致时才取消，避免吞掉 onGround 翻转/传送确认包导致服务端失同步
        if (stationary && ((C03PacketPlayer) (event.dq())).isOnGround() == aEg.thePlayer.onGround) {
            event.setCancelled(true);
        }
    };
}