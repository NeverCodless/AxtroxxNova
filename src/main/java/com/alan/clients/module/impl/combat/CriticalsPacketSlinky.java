package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * Criticals Packet，移植自 Slinky criticals.cpp 的 packet 分支：
 * 下落且最近攻击过时，扣住 C03 移动包，每包预算递增到 Max Delay 后原序放行。
 * 与 Criticals - Slinky（双模式）并存，专用于 packet 模式。
 */
@ModuleInfo(aliases = {"Criticals Packet - Slinky"}, description = "扣移动包暴击（Slinky Packet 变体）", category = Category.COMBAT)
public final class CriticalsPacketSlinky extends Module {

    private static final class HeldPacket {
        private final Packet<?> packet;
        private final long queuedAt;
        private final long budget;

        private HeldPacket(Packet<?> packet, long queuedAt, long budget) {
            this.packet = packet;
            this.queuedAt = queuedAt;
            this.budget = budget;
        }

        public Packet<?> packet() {
            return this.packet;
        }

        public long queuedAt() {
            return this.queuedAt;
        }

        public long budget() {
            return this.budget;
        }

    

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof HeldPacket)) return false;
            HeldPacket that = (HeldPacket) other;
            return java.util.Objects.equals(this.packet, that.packet) && this.queuedAt == that.queuedAt && this.budget == that.budget;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(packet, queuedAt, budget);
        }

        @Override
        public String toString() {
            return "HeldPacket[" + "packet=" + this.packet + ", " + "queuedAt=" + this.queuedAt + ", " + "budget=" + this.budget + "]";
        }
    }

    private final NumberValue maxDelay = new NumberValue("Max Delay", this, 200.0, 0.0, 1000.0, 10.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse pressed", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean armed;
    private int rollCooldown;
    private boolean lastRoll;
    private int lastAttackTick = Integer.MIN_VALUE;
    private double lastY = Double.NaN;
    private boolean falling;
    private long holdBudget;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer != null) {
            this.lastAttackTick = aEg.thePlayer.ticksExisted;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.armed = false;
            return;
        }
        if (this.rollCooldown > 0) {
            this.rollCooldown--;
        } else {
            this.rollCooldown = 10;
            this.lastRoll = ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue();
        }
        this.armed = this.lastRoll
                && aEg.thePlayer.ticksExisted - this.lastAttackTick < 11
                && (!this.requireMouse.wo() || aEg.gameSettings.cgK.isKeyDown())
                && (!this.requireWeapon.wo() || this.holdingWeapon());
        long now = System.currentTimeMillis();
        HeldPacket held;
        while ((held = this.queue.peek()) != null && now - held.queuedAt() >= held.budget()) {
            this.queue.poll();
            PacketUtil.sendNoEvent(held.packet());
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (!(event.dq() instanceof C03PacketPlayer) || !((C03PacketPlayer) (event.dq())).isMoving()) {
            return;
        }
        double y = ((C03PacketPlayer) (event.dq())).getY();
        if (((C03PacketPlayer) (event.dq())).isOnGround() || this.lastY > y) {
            this.falling = !((C03PacketPlayer) (event.dq())).isOnGround();
        }
        long max = this.maxDelay.wo().longValue();
        long budget = 0L;
        if (this.armed && this.falling) {
            budget = Math.min(max, max / 5L + this.holdBudget);
        }
        this.holdBudget = budget;
        this.lastY = y;
        if (budget > 0L) {
            event.setCancelled();
            this.queue.add(new HeldPacket(((C03PacketPlayer) (event.dq())), System.currentTimeMillis(), budget));
        }
    };

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
    }

    private void reset() {
        this.armed = false;
        this.lastY = Double.NaN;
        this.falling = false;
        this.holdBudget = 0L;
        this.rollCooldown = 0;
        this.lastRoll = false;
        HeldPacket held;
        while ((held = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(held.packet());
        }
    }
}