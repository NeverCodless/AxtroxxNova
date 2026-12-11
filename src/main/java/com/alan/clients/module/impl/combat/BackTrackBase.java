package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S14PacketEntity;

/**
 * BackTrack 公用底座：把其它实体的移动包延迟 N 毫秒再回放，
 * 让对手的碰撞箱看起来停在原地，便于打提前量。
 * 只延迟 S14 系列（相对移动/视角），不碰传送包，避免把实体直接卡飞。
 */
public abstract class BackTrackBase extends Module {

    protected NumberValue delay;
    protected BooleanValue playersOnly;
    private final ConcurrentLinkedQueue<Delayed> queue = new ConcurrentLinkedQueue<>();

    protected BackTrackBase(double delayDefault, boolean playersOnlyDefault) {
        this.delay = new NumberValue("Delay", this, delayDefault, 50.0, 1000.0, 10.0);
        this.playersOnly = new BooleanValue("Players Only", this, playersOnlyDefault);
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !(event.getPacket() instanceof S14PacketEntity)) {
            return;
        }
        int id = ((S14PacketEntity) (event.getPacket())).getEntityId();
        if (id == aEg.thePlayer.getEntityId()) {
            return;
        }
        // 网络线程不查世界实体表，玩家过滤留到主线程回放时再做
        event.setCancelled(true);
        this.queue.add(new Delayed(((S14PacketEntity) (event.getPacket())), System.currentTimeMillis(), id, aEg.theWorld));
        // 上限保护：GUI 打开或卡顿时 PreUpdate 不跑，队列不能无限涨
        if (this.queue.size() > 2000) {
            this.queue.poll();
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> this.flush(false);

    private void flush(boolean all) {
        if (aEg.theWorld == null) {
            // 已经退服/切世界时回放实体包没有意义，直接清空
            this.queue.clear();
            return;
        }
        long now = System.currentTimeMillis();
        Delayed delayed;
        while ((delayed = this.queue.peek()) != null) {
            if (!all && now - delayed.time < this.delay.wo().longValue()) {
                break;
            }
            this.queue.poll();
            if (delayed.world != aEg.theWorld) {
                continue;
            }
            if (this.playersOnly.wo() && !(aEg.theWorld.getEntityByID(delayed.entityId) instanceof EntityPlayer)) {
                continue;
            }
            PacketUtil.receiveNoEvent(delayed.packet);
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.queue.clear();

    @Override
    public void onDisable() {
        // 关闭时必须把积压包全部放掉，否则实体位置会永久落后
        this.flush(true);
    }

    private static final class Delayed {
        private final Packet<?> packet;
        private final long time;
        private final int entityId;
        private final net.minecraft.world.World world;

        private Delayed(Packet<?> packet, long time, int entityId, net.minecraft.world.World world) {
            this.packet = packet;
            this.time = time;
            this.entityId = entityId;
            this.world = world;
        }
    }
}
