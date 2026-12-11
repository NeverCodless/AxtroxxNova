package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.MovingObjectPosition;

/**
 * Criticals，移植自 Slinky C++：
 * Packet 模式在下落且有攻击意图时短暂扣住 C03 移动包，让服务端视角仍处于下落状态，到期的包原序放行。
 * Timer 模式在下落瞄实体时降 timerSpeed，结束后把损失 tick 以 boost 补回。
 * 每 10 tick 掷一次 Chance；可要求按住攻击键/手持剑斧/最近 10 tick 攻击过。
 */
@ModuleInfo(aliases = {"Criticals - Slinky"}, description = "滞空暴击（移植自 Slinky）", category = Category.COMBAT)
public final class CriticalsSlinky extends Module {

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

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Packet")).add(new SubMode("Timer")).setDefault("Packet");
    private final NumberValue maxDelay = new NumberValue("Max Delay", this, 200.0, 0.0, 1000.0, 10.0);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue requireMousePressed = new BooleanValue("Require mouse pressed", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final NumberValue timerSpeed = new NumberValue("Timer Speed", this, 0.5, 0.1, 1.0, 0.05);
    private final NumberValue boost = new NumberValue("Boost", this, 5.0, 0.0, 20.0, 1.0);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean packetArmed;
    private volatile int maxDelayMs;
    private int rollCooldown;
    private boolean lastRoll;
    private int lastAttackTick = Integer.MIN_VALUE;
    private double lastY = Double.NaN;
    private boolean falling;
    private long currentHoldBudget;
    private double accumulatedBoost;
    private boolean timerModified;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer != null) {
            this.lastAttackTick = aEg.thePlayer.ticksExisted;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        boolean act = this.shouldAct();
        if ("Packet".equals(this.mode.wo().getName())) {
            this.packetArmed = act;
            this.maxDelayMs = this.maxDelay.wo().intValue();
            if (this.timerModified) {
                aEg.timer.dzD = 1.0F;
                this.timerModified = false;
            }
        } else {
            this.packetArmed = false;
            boolean slow = act && !aEg.thePlayer.onGround && aEg.thePlayer.motionY < 0.0 && aEg.thePlayer.hurtTime != 10
                    && aEg.objectMouseOver != null
                    && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY;
            if (slow) {
                aEg.timer.dzD = this.timerSpeed.wo().floatValue();
                this.accumulatedBoost = Math.min(this.boost.wo().doubleValue(),
                        this.accumulatedBoost + (1.0 - this.timerSpeed.wo().doubleValue()) * 0.05);
                this.timerModified = true;
            } else if (this.timerModified) {
                aEg.timer.dzD = 1.0F;
                this.timerModified = false;
            }
        }
        this.flushQueue();
    };

    private boolean shouldAct() {
        if (this.rollCooldown > 0) {
            this.rollCooldown--;
        } else {
            this.rollCooldown = 10;
            this.lastRoll = ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue();
        }
        if (!this.lastRoll) {
            return false;
        }
        if (this.requireMousePressed.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        return aEg.thePlayer.ticksExisted - this.lastAttackTick < 11;
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (!(event.dq() instanceof C03PacketPlayer) || !((C03PacketPlayer) (event.dq())).isMoving()) {
            return;
        }
        double y = ((C03PacketPlayer) (event.dq())).getY();
        if (((C03PacketPlayer) (event.dq())).isOnGround() || this.lastY > y) {
            this.falling = !((C03PacketPlayer) (event.dq())).isOnGround();
        }
        long budget = 0L;
        if (this.packetArmed && this.falling) {
            budget = Math.min(this.maxDelayMs, this.maxDelayMs / 5L + this.currentHoldBudget);
        }
        this.currentHoldBudget = budget;
        this.lastY = y;
        if (budget > 0L) {
            event.setCancelled();
            this.queue.add(new HeldPacket(((C03PacketPlayer) (event.dq())), System.currentTimeMillis(), budget));
        }
    };

    private void flushQueue() {
        long now = System.currentTimeMillis();
        HeldPacket held;
        while ((held = this.queue.peek()) != null && now - held.queuedAt() >= held.budget()) {
            this.queue.poll();
            PacketUtil.sendNoEvent(held.packet());
        }
    }

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.timerModified) {
            aEg.timer.dzD = 1.0F;
            this.timerModified = false;
        }
        if (this.accumulatedBoost >= 1.0) {
            int whole = (int)this.accumulatedBoost;
            aEg.timer.dzE += whole;
            this.accumulatedBoost -= whole;
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.resetState();

    @Override
    public void onDisable() {
        this.resetState();
        // 关闭时必须把全局 timer 倍率复位，否则会永久沿用本模块最后一次写入的档位
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
    }

    private void resetState() {
        if (aEg.thePlayer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.packetArmed = false;
        this.timerModified = false;
        this.accumulatedBoost = 0.0;
        this.lastY = Double.NaN;
        this.falling = false;
        this.currentHoldBudget = 0L;
        this.rollCooldown = 0;
        this.lastRoll = false;
        while (!this.queue.isEmpty()) {
            HeldPacket held = this.queue.poll();
            if (held != null) {
                PacketUtil.sendNoEvent(held.packet());
            }
        }
    }
}