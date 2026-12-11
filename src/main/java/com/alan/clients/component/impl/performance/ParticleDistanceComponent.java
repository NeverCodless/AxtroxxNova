package com.alan.clients.component.impl.performance;

import com.alan.clients.component.Component;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import net.minecraft.network.play.server.S2APacketParticles;

public class ParticleDistanceComponent extends Component {
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var0 -> {
        // 包在 Netty 线程处理，切世界/断线时 thePlayer 可能已为空
        if (aEg.thePlayer == null) {
            return;
        }
        if (var0.getPacket() instanceof S2APacketParticles
            && aEg.thePlayer.getDistanceSq(((S2APacketParticles) (var0.getPacket())).getXCoordinate(), ((S2APacketParticles) (var0.getPacket())).getYCoordinate(), ((S2APacketParticles) (var0.getPacket())).getZCoordinate())
                >= 36.0) {
            var0.setCancelled();
        }
    };

    public ParticleDistanceComponent() {
    }
}
