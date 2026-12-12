package com.alan.clients.module.impl.player.nofall;

import com.alan.clients.module.impl.player.NoFall;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.Mode;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.packet.PacketUtil;
import net.minecraft.network.play.client.C03PacketPlayer;

public class MatrixNoFall extends Mode<NoFall> {
    private int fallStage = 0;
    private boolean fallTriggered = false;
    private volatile boolean pendingGroundSpoof = false;
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = var1x -> {
        if (Math.round(aEg.thePlayer.fallDistance) - aEg.thePlayer.motionY > 3.0) {
            aEg.thePlayer.motionY = 0.0;
            aEg.thePlayer.fallDistance = 0.0F;
            aEg.thePlayer.motionX *= 0.1;
            aEg.thePlayer.motionZ *= 0.1;
            this.pendingGroundSpoof = true;
        }

        if (aEg.thePlayer.fallDistance / 3.0F > this.fallStage) {
            this.fallStage = Math.round(aEg.thePlayer.fallDistance) / 3;
            this.fallTriggered = true;
        }

        if (aEg.thePlayer.onGround) {
            this.fallStage = 0;
        }
    };
    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = var1x -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (var1x.dq() instanceof C03PacketPlayer && this.pendingGroundSpoof) {
            ((C03PacketPlayer) (var1x.dq())).aO = false;
            PacketUtil.sendNoEvent(new C03PacketPlayer(true));
            this.pendingGroundSpoof = false;
            // timer.dzD 是全局倍率，主线程 tick 也在读；Netty 线程不能直接写
            MainThreadUtil.run(() -> {
                if (aEg.timer != null) {
                    aEg.timer.dzD = 0.5F;
                }
            });
        }
    };

    public MatrixNoFall(String var1, NoFall noFall) {
        super(var1, noFall);
    }

    @Override
    public void onEnable() {
        this.pendingGroundSpoof = false;
        this.fallTriggered = false;
        this.fallStage = 0;
    }

    @Override
    public void onDisable() {
        // 关闭时必须把全局 timer 倍率复位，否则会永久沿用本模块最后一次写入的档位
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
    }
}
