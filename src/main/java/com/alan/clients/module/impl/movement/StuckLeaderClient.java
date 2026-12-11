package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * Stuck，移植自 LeaderClient：
 * 开启后锁死移动与速度，并拦截除位置包外的发送包，相当于原地“定住”。
 * 原版把所有非 C03 包都取消，这里额外放行 KeepAlive，
 * 否则挂机超过 30 秒会被服务端判超时踢掉。
 * 注意：该 jar 的 C00PacketKeepAlive 类被裁掉了，只能按类名判断。
 */
@ModuleInfo(aliases = {"Stuck - LeaderClient"}, description = "原地定身（移植自 LeaderClient）", category = Category.MOVEMENT)
public final class StuckLeaderClient extends Module {

    private final BooleanValue cancelPackets = new BooleanValue("Cancel Packets", this, true);

    private double savedMotionX;
    private double savedMotionY;
    private double savedMotionZ;
    private boolean frozen;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.frozen = true;
        aEg.thePlayer.motionX = 0.0;
        aEg.thePlayer.motionY = 0.0;
        aEg.thePlayer.motionZ = 0.0;
        // 同时清空输入，防止原版在移动逻辑里重新给速度
        aEg.thePlayer.movementInput.moveForward = 0.0F;
        aEg.thePlayer.movementInput.moveStrafe = 0.0F;
        aEg.thePlayer.movementInput.jump = false;
        aEg.thePlayer.movementInput.sneak = false;
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (!this.frozen || !this.cancelPackets.wo()) {
            return;
        }
        Packet<?> packet = event.dq();
        if (packet instanceof C03PacketPlayer
                || packet.getClass().getName().contains("KeepAlive")) {
            return;
        }
        event.setCancelled();
    };

    @Override
    public void onEnable() {
        if (aEg.thePlayer != null) {
            this.savedMotionX = aEg.thePlayer.motionX;
            this.savedMotionY = aEg.thePlayer.motionY;
            this.savedMotionZ = aEg.thePlayer.motionZ;
        }
        this.frozen = false;
    }

    @Override
    public void onDisable() {
        this.frozen = false;
        if (aEg.thePlayer != null) {
            // 还原开启瞬间的速度，避免关闭后突然掉下去或弹飞
            aEg.thePlayer.motionX = this.savedMotionX;
            aEg.thePlayer.motionY = this.savedMotionY;
            aEg.thePlayer.motionZ = this.savedMotionZ;
        }
    }
}
