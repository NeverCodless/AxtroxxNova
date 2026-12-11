package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.LinkedList;
import java.util.Queue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * FakeLag 公用底座：扣住移动包 N 毫秒再发，制造假延迟。
 * Only Moving 开启时只延迟带位移的 C03，空包照常发，防止服务端踢人。
 */
public abstract class FakeLagBase extends Module {

    protected NumberValue delayMs;
    protected BooleanValue onlyMoving;

    private final Queue<Object[]> held = new java.util.concurrent.ConcurrentLinkedQueue<>();

    protected FakeLagBase(double delayDefault) {
        this.delayMs = new NumberValue("Delay (ms)", this, delayDefault, 50.0, 2000.0, 10.0);
        this.onlyMoving = new BooleanValue("Only Moving", this, true);
    }

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || event.isCancelled()) {
            return;
        }
        Packet<?> packet = event.dq();
        if (!(packet instanceof C03PacketPlayer)) {
            return;
        }
        if (this.onlyMoving.wo() && !((C03PacketPlayer) (packet)).isMoving()) {
            return;
        }
        event.setCancelled(true);
        this.held.add(new Object[]{packet, System.currentTimeMillis() + this.delayMs.wo().longValue(), aEg.theWorld});
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.theWorld == null) {
            this.held.clear();
            return;
        }
        long now = System.currentTimeMillis();
        while (!this.held.isEmpty()) {
            Object[] entry = this.held.peek();
            if (entry[2] != aEg.theWorld) {
                this.held.poll();
                continue;
            }
            if ((long) entry[1] > now) {
                break;
            }
            this.held.poll();
            PacketUtil.sendNoEvent((Packet<?>) entry[0]);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.held.clear();

    @Override
    public void onDisable() {
        for (Object[] entry : this.held) {
            if (entry[2] == aEg.theWorld) {
                PacketUtil.sendNoEvent((Packet<?>) entry[0]);
            }
        }
        this.held.clear();
    }
}
