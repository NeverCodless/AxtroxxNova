package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;

/**
 * AntiKnockback，移植自 RavenB4：
 * 自己的 S12/S27 满足条件时先缩放击退，再把该包及后续收包暂存 Delay ms，到期按原序回放。
 * 支持地面/空中/下落/燃烧/爆炸/移动过滤与 Cancel interval；Damage boost/Lobby 检测未复刻。
 */
@ModuleInfo(aliases = {"AntiKnockback - RavenB4"}, description = "击退缩放与延迟（移植自 RavenB4）", category = Category.COMBAT)
public final class AntiKnockbackRavenB4 extends Module {

    private static final class HeldPacket {
        private final Packet<?> packet;

        private HeldPacket(Packet<?> packet) {
            this.packet = packet;
        }

        public Packet<?> packet() {
            return this.packet;
        }

    

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof HeldPacket)) return false;
            HeldPacket that = (HeldPacket) other;
            return java.util.Objects.equals(this.packet, that.packet);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(packet);
        }

        @Override
        public String toString() {
            return "HeldPacket[" + "packet=" + this.packet + "]";
        }
    }

    private final NumberValue horizontal = new NumberValue("Horizontal", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical", this, 100.0, 0.0, 200.0, 1.0);
    private final NumberValue delay = new NumberValue("Delay", this, 250.0, 0.0, 1000.0, 10.0);
    private final NumberValue cancelInterval = new NumberValue("Cancel interval", this, 0.0, 0.0, 1000.0, 10.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue onlyWhileMoving = new BooleanValue("Only while moving", this, false);
    private final BooleanValue cancelBurning = new BooleanValue("Cancel burning", this, false);
    private final BooleanValue cancelExplosion = new BooleanValue("Cancel explosion", this, true);
    private final BooleanValue cancelGround = new BooleanValue("Cancel ground", this, true);
    private final BooleanValue cancelOffGround = new BooleanValue("Cancel off ground", this, true);
    private final BooleanValue cancelWhileFalling = new BooleanValue("Cancel while falling", this, true);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean holding;
    private volatile long deadline;
    private volatile long lastVelocity;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (this.holding) {
            event.setCancelled(true);
            this.queue.add(new HeldPacket(packet));
            return;
        }
        boolean velocity = packet instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (packet)).getEntityID() == aEg.thePlayer.getEntityId();
        boolean explosion = this.cancelExplosion.wo() && packet instanceof S27PacketExplosion;
        if (!velocity && !explosion || !this.allowed()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastVelocity < this.cancelInterval.wo().longValue()) {
            return;
        }
        if (velocity) {
            S12PacketEntityVelocity knockback = (S12PacketEntityVelocity)packet;
            double h = this.horizontal.wo().doubleValue() / 100.0;
            double v = this.vertical.wo().doubleValue() / 100.0;
            knockback.motionX = (int)Math.round(knockback.motionX * h);
            knockback.motionY = (int)Math.round(knockback.motionY * v);
            knockback.motionZ = (int)Math.round(knockback.motionZ * h);
        }
        this.lastVelocity = now;
        if (this.delay.wo().longValue() <= 0L) {
            return;
        }
        this.holding = true;
        this.deadline = now + this.delay.wo().longValue();
        event.setCancelled(true);
        this.queue.add(new HeldPacket(packet));
    };

    private boolean allowed() {
        if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()) {
            return false;
        }
        if (this.onlyWhileMoving.wo() && aEg.thePlayer.moveForward == 0.0F && aEg.thePlayer.moveStrafing == 0.0F) {
            return false;
        }
        if (aEg.thePlayer.isBurning() && !this.cancelBurning.wo()) {
            return false;
        }
        if (aEg.thePlayer.onGround && !this.cancelGround.wo() || !aEg.thePlayer.onGround && !this.cancelOffGround.wo()) {
            return false;
        }
        return aEg.thePlayer.fallDistance <= 0.0F || this.cancelWhileFalling.wo();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.holding && System.currentTimeMillis() >= this.deadline) {
            this.flush();
        }
    };

    private void flush() {
        this.holding = false;
        HeldPacket held;
        while ((held = this.queue.poll()) != null) {
            PacketUtil.receiveNoEvent(held.packet());
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.queue.clear();
        this.holding = false;
        this.deadline = 0L;
    };

    @Override
    public void onDisable() {
        this.flush();
    }
}
