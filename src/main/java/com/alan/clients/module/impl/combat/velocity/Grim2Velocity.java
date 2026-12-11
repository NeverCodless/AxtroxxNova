package com.alan.clients.module.impl.combat.velocity;

import com.alan.clients.module.impl.combat.Velocity;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.chat.ChatUtil;
import java.util.Random;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.client.C03PacketPlayer.C06PacketPlayerPosLook;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

public final class Grim2Velocity extends Mode<Velocity> {
    private final BooleanValue fullRotationFix = new BooleanValue("Full Rotation Fix", this, true);
    private final BooleanValue fakeS08 = new BooleanValue("Fake S08", this, true);
    private final BooleanValue cancelVelocity = new BooleanValue("Cancel Velocity", this, true);
    private final NumberValue up = new NumberValue("Rotation Noise", this, 0.001, 0.0, 0.1, 0.001);
    private final BooleanValue debugLog = new BooleanValue("Debug Log", this, false);
    private final Random random = new Random();
    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = var1x -> {
        if (aEg.thePlayer != null && aEg.theWorld != null) {
            if (this.fullRotationFix.wo() && var1x.dq() instanceof C03PacketPlayer && ((C03PacketPlayer) (var1x.dq())).afG()) {
                float f = ((C03PacketPlayer) (var1x.dq())).getYaw();
                float f1 = ((C03PacketPlayer) (var1x.dq())).getPitch();
                if (this.h(f) || this.h(f1)) {
                    float f2 = this.up.wo().floatValue();
                    float f3 = f + (this.random.nextBoolean() ? 1 : -1) * f2;
                    float f4 = f1 + (this.random.nextBoolean() ? 1 : -1) * f2;
                    C03PacketPlayer c03packetplayer1;
                    if (((C03PacketPlayer) (var1x.dq())).isMoving()) {
                        c03packetplayer1 = new C06PacketPlayerPosLook(
                            ((C03PacketPlayer) (var1x.dq())).afD(), ((C03PacketPlayer) (var1x.dq())).afE(), ((C03PacketPlayer) (var1x.dq())).afF(), f3, f4, ((C03PacketPlayer) (var1x.dq())).isOnGround()
                        );
                    } else {
                        c03packetplayer1 = new C05PacketPlayerLook(f3, f4, ((C03PacketPlayer) (var1x.dq())).isOnGround());
                    }

                    var1x.setPacket(c03packetplayer1);
                    this.debug("Full rotation bypass");
                }
            }
        }
    };
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var1x -> {
        if (aEg.thePlayer != null && aEg.theWorld != null) {
            Packet packet = var1x.getPacket();
            if (this.fakeS08.wo() && packet instanceof S08PacketPlayerPosLook) {
                var1x.setCancelled(true);
                // 收包在 Netty 线程：setPosition/motion 写入回主线程
                MainThreadUtil.run(() -> {
                    if (aEg.thePlayer != null) {
                        aEg.thePlayer.setPosition(((S08PacketPlayerPosLook) (packet)).getX(), ((S08PacketPlayerPosLook) (packet)).getY(), ((S08PacketPlayerPosLook) (packet)).getZ());
                        aEg.thePlayer.motionX = 0.0;
                        aEg.thePlayer.motionY = 0.0;
                        aEg.thePlayer.motionZ = 0.0;
                    }
                });
                this.debug("Fake S08");
            }

            if (this.cancelVelocity.wo()
                && packet instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (packet)).getEntityID() == aEg.thePlayer.getEntityId()) {
                var1x.setCancelled(true);
                this.debug("Velocity cancelled");
            }
        }
    };

    public Grim2Velocity(String var1, Velocity velocity) {
        super(var1, velocity);
    }

    private boolean h(float var1) {
        float f = Math.abs(var1 % 90.0F);
        return f < 0.01F || f > 89.99F;
    }

    private void debug(String var1) {
        if (this.debugLog.wo()) {
            ChatUtil.b("§8[§cGrimVelocity2§8] §7" + var1);
        }
    }
}
