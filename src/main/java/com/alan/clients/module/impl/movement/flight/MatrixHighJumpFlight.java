package com.alan.clients.module.impl.movement.flight;

import com.alan.clients.module.impl.movement.Flight;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

public class MatrixHighJumpFlight extends Mode<Flight> {
    private final BooleanValue selfDamage = new BooleanValue("Self Damage", this, false);
    private final NumberValue height = new NumberValue("Height", this, 1.0, 0.42, 7.0, 0.1);
    private int damageJumps;
    private volatile boolean restoreMotion;
    private volatile boolean boosting;
    private volatile double savedMotionX;
    private volatile double savedMotionY;
    private volatile double savedMotionZ;
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = var1x -> {
        if (this.boosting) {
            aEg.thePlayer.motionY = this.height.wo().doubleValue();
        }

        if (aEg.thePlayer.hurtTime >= 1 && aEg.thePlayer.hurtTime <= 8) {
            if (aEg.thePlayer.onGround) {
                aEg.thePlayer.jump();
            } else if (aEg.thePlayer.motionY < 0.2) {
                this.boosting = true;
            }
        }

        if (this.damageJumps < 4 && this.selfDamage.wo() && aEg.thePlayer.onGround) {
            aEg.thePlayer.jump();
            this.damageJumps++;
        }
    };
    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = var1x -> {
        if (this.damageJumps < 4 && this.selfDamage.wo()) {
            var1x.setOnGround(false);
        }
        // restoreMotion 原本放在 PacketSendEvent Netty 线程里改 motionX/Y/Z，
        // 这里统一移回主线程 PreMotionEvent：每次进入就恢复一份
        if (this.restoreMotion) {
            this.restoreMotion = false;
            if (aEg.thePlayer != null) {
                aEg.thePlayer.motionX = this.savedMotionX;
                aEg.thePlayer.motionY = this.savedMotionY;
                aEg.thePlayer.motionZ = this.savedMotionZ;
            }
        }
    };
    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = var1x -> {
        if (aEg.thePlayer == null) {
            return;
        }
        // 这里原本写了 motionX/Y/Z，现在只做状态位清理；真正的恢复挪到上面的 onPreMotion
        if (var1x.dq() instanceof C06PacketPlayerPosLook && this.restoreMotion) {
            // 触发过就等主线程下一次 PreMotion 应用
        }
    };
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var1x -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Packet packet = var1x.getPacket();
        if (this.boosting && packet instanceof S08PacketPlayerPosLook) {
            // 只在 Netty 线程抓标量存模块字段，真正把 motionX/Y/Z 写回玩家的动作挪到主线程 PreMotion
            this.restoreMotion = true;
            this.savedMotionX = aEg.thePlayer.motionX;
            this.savedMotionY = aEg.thePlayer.motionY;
            this.savedMotionZ = aEg.thePlayer.motionZ;
            this.boosting = false;
        }
    };

    public MatrixHighJumpFlight(String var1, Flight flight) {
        super(var1, flight);
    }

    @Override
    public void onEnable() {
        this.damageJumps = 0;
        this.boosting = false;
        this.restoreMotion = false;
    }

    @Override
    public void onDisable() {
        MoveUtil.stop();
    }
}
