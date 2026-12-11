package com.alan.clients.module.impl.combat.velocity;

import com.alan.clients.module.impl.combat.Velocity;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.packet.PacketUtil;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S32PacketConfirmTransaction;
import net.minecraft.world.World;

public class DelayVelocity extends Mode<Velocity> {
    private final NumberValue delayTicks = new NumberValue("Delay (ticks)", this, 5, 0, 40, 1);
    private final BooleanValue pingSpoof = new BooleanValue("Delay Explosions", this, true);
    private final Queue<Delayed> velocityPackets = new ConcurrentLinkedQueue<>();
    private boolean to;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceiveEvent = var1x -> {
        if (this.to || aEg.thePlayer == null || aEg.theWorld == null || var1x.isCancelled()) {
            return;
        }
        Packet packet = var1x.getPacket();
        int delay = this.delayTicks.wo().intValue();
        int executeTick = aEg.thePlayer.ticksExisted + delay;
        if (packet instanceof S12PacketEntityVelocity) {
            if (((S12PacketEntityVelocity) (packet)).getEntityID() == aEg.thePlayer.getEntityId()) {
                var1x.setCancelled();
                this.velocityPackets.add(new Delayed(((S12PacketEntityVelocity) (packet)), executeTick, aEg.theWorld));
            }
        } else if (packet instanceof S32PacketConfirmTransaction) {
            var1x.setCancelled();
            this.velocityPackets.add(new Delayed(((S32PacketConfirmTransaction) (packet)), executeTick, aEg.theWorld));
        } else if (this.pingSpoof.wo() && packet instanceof S27PacketExplosion) {
            var1x.setCancelled();
            this.velocityPackets.add(new Delayed(((S27PacketExplosion) (packet)), executeTick, aEg.theWorld));
        }
    };

    @EventLink
    public final Listener<TickEvent> onTick = var1x -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.velocityPackets.clear();
            return;
        }
        int currentTick = aEg.thePlayer.ticksExisted;
        while (!this.velocityPackets.isEmpty()) {
            Delayed delayed = this.velocityPackets.peek();
            if (delayed.world != aEg.theWorld) {
                this.velocityPackets.poll();
                continue;
            }
            if (delayed.executeTick > currentTick) {
                break;
            }
            this.velocityPackets.poll();
            this.to = true;
            try {
                PacketUtil.receive(delayed.packet);
            } finally {
                this.to = false;
            }
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.velocityPackets.clear();

    public DelayVelocity(String var1, Velocity velocity) {
        super(var1, velocity);
    }

    @Override
    public void onDisable() {
        for (Delayed delayed : this.velocityPackets) {
            if (delayed.world == aEg.theWorld) {
                this.to = true;
                try {
                    PacketUtil.receive(delayed.packet);
                } finally {
                    this.to = false;
                }
            }
        }
        this.velocityPackets.clear();
    }

    private static final class Delayed {
        private final Packet<?> packet;
        private final int executeTick;
        private final World world;

        private Delayed(Packet<?> packet, int executeTick, World world) {
            this.packet = packet;
            this.executeTick = executeTick;
            this.world = world;
        }
    }
}
