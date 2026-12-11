package com.alan.clients.component.impl.event;

import com.alan.clients.component.Component;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.vector.Vector3d;
import net.minecraft.entity.Entity;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.world.World;

public class EntityTickComponent extends Component {
    @EventLink(value = 0)
    public final Listener<PacketSendEvent> onPacketSend = var0 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || var0.isCancelled()) {
            return;
        }
        Packet packet = var0.dq();
        if (packet instanceof C08PacketPlayerBlockPlacement
                && !((C08PacketPlayerBlockPlacement) (packet)).getPosition().h(new Vector3d(-1.0, -1.0, -1.0))) {
            World world = aEg.theWorld;
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer != null && aEg.theWorld == world) {
                    aEg.thePlayer.crH = 0;
                }
            });
        }
    };

    @EventLink(value = 0)
    public final Listener<AttackEvent> onAttack = var0 -> {
        if (aEg.thePlayer != null) {
            aEg.thePlayer.aY = 0;
        }
    };

    @EventLink(value = 0)
    public final Listener<PacketReceiveEvent> onPacketReceive = var0 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || var0.isCancelled()) {
            return;
        }
        Packet packet = var0.getPacket();
        World world = aEg.theWorld;
        if (packet instanceof S12PacketEntityVelocity) {
            int entityId = ((S12PacketEntityVelocity) (packet)).getEntityID();
            double x = ((S12PacketEntityVelocity) (packet)).motionX / 8000.0;
            double y = ((S12PacketEntityVelocity) (packet)).motionY / 8000.0;
            double z = ((S12PacketEntityVelocity) (packet)).motionZ / 8000.0;
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer == null || aEg.theWorld != world) {
                    return;
                }
                Entity entity = world.getEntityByID(entityId);
                if (entity == null) {
                    return;
                }
                entity.crI = x;
                entity.crJ = y;
                entity.crK = z;
                entity.ae = 0;
                if (y > 0.1 && Math.hypot(z, x) > 0.2) {
                    entity.crG = 0;
                }
            });
        } else if (packet instanceof S08PacketPlayerPosLook) {
            MainThreadUtil.run(() -> {
                if (aEg.thePlayer != null && aEg.theWorld == world) {
                    aEg.thePlayer.Zl = 0;
                }
            });
        }
    };

    public EntityTickComponent() {
    }
}
