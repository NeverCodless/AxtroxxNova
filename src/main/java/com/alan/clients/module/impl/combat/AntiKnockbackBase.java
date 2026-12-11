package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.LinkedList;
import java.util.Queue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;

/**
 * AntiKnockback 公用底座。
 * Cancel：直接吃掉 S12；Reduce：按百分比缩放水平击退；Delay：先扣包，N tick 后再交给客户端。
 * 三种模式对应 Zen(NoXZ)、Raven(Reduce)、Myau(KnockbackDelay) 的真实处理方式。
 */
public abstract class AntiKnockbackBase extends Module {

    protected ModeValue mode;
    protected NumberValue horizontal;
    protected NumberValue delayTicks;

    private final Queue<Object[]> buffer = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private int tickCounter;

    protected AntiKnockbackBase(String defaultMode, double horizontalDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Cancel")).add(new SubMode("Reduce")).add(new SubMode("Delay"))
                .setDefault(defaultMode);
        this.horizontal = new NumberValue("Horizontal", this, horizontalDefault, 0.0, 100.0, 1.0);
        this.delayTicks = new NumberValue("Delay Ticks", this, 5.0, 1.0, 20.0, 1.0);
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || event.isCancelled()) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (!(packet instanceof S12PacketEntityVelocity)
                || ((S12PacketEntityVelocity) (packet)).getEntityID() != aEg.thePlayer.getEntityId()) {
            return;
        }

        String current = this.mode.wo().getName();
        if ("Cancel".equals(current)) {
            event.setCancelled(true);
        } else if ("Reduce".equals(current)) {
            double factor = this.horizontal.wo().doubleValue() / 100.0;
            ((S12PacketEntityVelocity) (packet)).motionX = (int) (((S12PacketEntityVelocity) (packet)).motionX * factor);
            ((S12PacketEntityVelocity) (packet)).motionZ = (int) (((S12PacketEntityVelocity) (packet)).motionZ * factor);
            event.setPacket(((S12PacketEntityVelocity) (packet)));
        } else {
            // 延迟模式：先扣住包，到点再手动投递给客户端，避免本地立刻被击退
            event.setCancelled(true);
            this.buffer.add(new Object[]{((S12PacketEntityVelocity) (packet)), this.tickCounter + this.delayTicks.wo().intValue(), aEg.theWorld});
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.theWorld == null) {
            this.buffer.clear();
            return;
        }
        this.tickCounter++;
        while (!this.buffer.isEmpty()) {
            Object[] entry = this.buffer.peek();
            if (entry[2] != aEg.theWorld) {
                this.buffer.poll();
                continue;
            }
            if ((int) entry[1] > this.tickCounter) {
                break;
            }
            this.buffer.poll();
            PacketUtil.receiveNoEvent((Packet<?>) entry[0]);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.buffer.clear();
        this.tickCounter = 0;
    };

    @Override
    public void onDisable() {
        for (Object[] entry : this.buffer) {
            if (entry[2] == aEg.theWorld) {
                PacketUtil.receiveNoEvent((Packet<?>) entry[0]);
            }
        }
        this.buffer.clear();
        this.tickCounter = 0;
    }
}
