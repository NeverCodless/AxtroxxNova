package com.alan.clients.module.impl.combat.velocity;

import com.alan.clients.module.impl.combat.Velocity;
import com.alan.clients.module.impl.movement.Flight;
import com.alan.clients.module.impl.movement.LongJump;
import com.alan.clients.module.impl.movement.Speed;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.chat.ChatUtil;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;

public final class WatchdogDamageBoostFlyDisablerVelocity extends Mode<Velocity> {
    private final NumberValue horizontal = new NumberValue("Horizontal", this, 0, 0, 100, 1);
    private final NumberValue vertical = new NumberValue("Vertical", this, 0, 0, 100, 1);
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var1x -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if ((!this.getParent().onSwing.wo() || aEg.thePlayer.isSwingInProgress)
            && !var1x.isCancelled()
            && !this.e(Flight.class).isEnabled()
            && !this.e(LongJump.class).isEnabled()) {
            Packet packet = var1x.getPacket();
            double d0 = this.horizontal.wo().doubleValue();
            double d1 = this.vertical.wo().doubleValue();
            if (packet instanceof S12PacketEntityVelocity && ((S12PacketEntityVelocity) (packet)).getEntityID() == aEg.thePlayer.getEntityId()) {
                if (!this.e(Speed.class).isEnabled()
                    || aEg.thePlayer.tR <= 0
                    || !(MoveUtil.speed() < Math.hypot(((S12PacketEntityVelocity) (packet)).getMotionX() / 8000.0, ((S12PacketEntityVelocity) (packet)).getMotionZ() / 8000.0))) {
                    if (!aEg.thePlayer.onGround || this.e(Speed.class).isEnabled()) {
                        ChatUtil.b("no boost");
                        var1x.setCancelled();
                    } else if (!this.e(Speed.class).isEnabled()) {
                        var1x.setCancelled();
                        double motionY = ((S12PacketEntityVelocity) (packet)).getMotionY() / 8000.0;
                        // 收包在 Netty 线程：motion 写入回主线程
                        MainThreadUtil.run(() -> {
                            if (aEg.thePlayer != null) {
                                aEg.thePlayer.motionY = motionY;
                            }
                        });
                    }
                }

                var1x.setPacket(((S12PacketEntityVelocity) (packet)));
            }

            if (packet instanceof S27PacketExplosion) {
                if (d0 == 0.0 && d1 == 0.0) {
                    var1x.setCancelled();
                    return;
                }

                ((S27PacketExplosion) (packet)).posX *= d0 / 100.0;
                ((S27PacketExplosion) (packet)).posY *= d1 / 100.0;
                ((S27PacketExplosion) (packet)).posZ *= d0 / 100.0;
                var1x.setPacket(((S27PacketExplosion) (packet)));
            }
        }
    };

    public WatchdogDamageBoostFlyDisablerVelocity(String var1, Velocity velocity) {
        super(var1, velocity);
    }
}
