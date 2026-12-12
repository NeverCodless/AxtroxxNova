package com.alan.clients.module.impl.player.scaffold.tower;

import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.Mode;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * MMCTower：放置 tower 方块时，关闭跳跃键、取消冲刺、给一个固定 motionY=0.42。
 * PacketSendEvent 由 Netty 线程触发，把所有 thePlayer / gameSettings 写迁回主线程的 MainThreadUtil.run。
 */
public class MMCTower extends Mode<Scaffold> {
    private static final float TOWER_MOTION_Y = 0.42F;

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = var0 -> {
        if (aEg.thePlayer == null || aEg.gameSettings == null) {
            return;
        }
        Packet packet = var0.dq();
        if (!aEg.gameSettings.keyBindJump.isKeyDown()
                || !(packet instanceof C08PacketPlayerBlockPlacement)) {
            return;
        }
        // 标量先在 Netty 线程抓下来，不 new BlockPos / 不动玩家
        final C08PacketPlayerBlockPlacement blockPacket = (C08PacketPlayerBlockPlacement) packet;
        final int entityId = aEg.thePlayer.getEntityId();
        final int targetY = (int) Math.round(aEg.thePlayer.posY - 1.4);
        final int tx = blockPacket.getPosition().getX();
        final int tz = blockPacket.getPosition().getZ();
        if (tx == aEg.thePlayer.posX && tz == aEg.thePlayer.posZ && blockPacket.getPosition().getY() == targetY) {
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer == null || aEg.thePlayer.getEntityId() != entityId) {
                    return;
                }
                if (aEg.gameSettings != null && aEg.gameSettings.cgG != null) {
                    aEg.gameSettings.cgG.setPressed(false);
                }
                aEg.thePlayer.setSprinting(false);
                aEg.thePlayer.motionY = TOWER_MOTION_Y;
            });
        }
    };

    public MMCTower(String var1, Scaffold scaffold) {
        super(var1, scaffold);
    }

    @Override
    public void onDisable() {
        // 放方块回调里强制松开疾跑键，切模式时按物理输入还原
        if (aEg.gameSettings != null && aEg.gameSettings.cgG != null) {
            aEg.gameSettings.cgG.setPressed(net.minecraft.client.settings.GameSettings.isKeyDown(aEg.gameSettings.cgG));
        }
    }
}
