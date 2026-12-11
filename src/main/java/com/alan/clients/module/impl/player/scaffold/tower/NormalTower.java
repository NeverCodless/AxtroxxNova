package com.alan.clients.module.impl.player.scaffold.tower;

import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.Mode;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;

/**
 * NormalTower：预放置 tower 方块时额外把 motionY 钳到 -0.0784，避免放置两格下方的块。
 * PacketSendEvent 在 Netty 线程触发，禁止直接写 thePlayer.motionY，统一用 MainThreadUtil.run。
 */
public class NormalTower extends Mode<Scaffold> {
    private static final double MOTION_Y_CAP = -0.0784000015258789;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var0 -> {
        if (aEg.gameSettings.keyBindJump.isKeyDown() && aEg.thePlayer.onGround) {
            aEg.thePlayer.motionY = 0.42F;
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = var0 -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Packet packet = var0.dq();
        if (!(packet instanceof C08PacketPlayerBlockPlacement)) {
            return;
        }
        double motionY = aEg.thePlayer.motionY;
        BlockPos target = ((C08PacketPlayerBlockPlacement) packet).getPosition();
        // 关键：不要在 Netty 线程里直接 new BlockPos / 读世界，先把标量存下来
        final int entityId = aEg.thePlayer.getEntityId();
        final int tx = target.getX();
        final int tz = target.getZ();
        final int groundBlockY = (int) Math.floor(aEg.thePlayer.posY) - 2;
        if (motionY > MOTION_Y_CAP && tx == aEg.thePlayer.posX && tz == aEg.thePlayer.posZ
                && target.getY() == groundBlockY) {
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer != null && aEg.thePlayer.getEntityId() == entityId) {
                    aEg.thePlayer.motionY = (float) MOTION_Y_CAP;
                }
            });
        }
    };

    public NormalTower(String var1, Scaffold scaffold) {
        super(var1, scaffold);
    }
}
