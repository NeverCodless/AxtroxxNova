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
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.MovingObjectPosition;

/**
 * Criticals Lag，移植自 Augustus Lag 模式：
 * 目标受伤未结束（hurtTime>2）或 Force Lag 时扣住 C03，LagDuration 后放行。
 * 与 Criticals - Augustus / NoGround 变体独立。
 */
@ModuleInfo(aliases = {"Criticals Lag - Augustus"}, description = "Lag 暴击（Augustus 变体）", category = Category.COMBAT)
public final class CriticalsLagAugustus extends Module {

    private static final class HeldPacket {
        private final Packet<?> packet;
        private final long queuedAt;

        private HeldPacket(Packet<?> packet, long queuedAt) {
            this.packet = packet;
            this.queuedAt = queuedAt;
        }

        public Packet<?> packet() {
            return this.packet;
        }

        public long queuedAt() {
            return this.queuedAt;
        }

    

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof HeldPacket)) return false;
            HeldPacket that = (HeldPacket) other;
            return java.util.Objects.equals(this.packet, that.packet) && this.queuedAt == that.queuedAt;
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(packet, queuedAt);
        }

        @Override
        public String toString() {
            return "HeldPacket[" + "packet=" + this.packet + ", " + "queuedAt=" + this.queuedAt + "]";
        }
    }

    private final NumberValue lagDuration = new NumberValue("Lag Duration", this, 200.0, 0.0, 400.0, 10.0);
    private final BooleanValue forceLag = new BooleanValue("Force Lag", this, true);
    private final BooleanValue onlyWhileJumpKeyPressed = new BooleanValue("Only while jump key pressed", this, false);
    private final BooleanValue onlyWhileKillAuraTarget = new BooleanValue("Only while KillAura target", this, false);
    private final BooleanValue criticalsInAir = new BooleanValue("Criticals in air", this, true);
    private final BooleanValue criticalsOnGround = new BooleanValue("Criticals on ground", this, true);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private boolean delaying;
    private long lagStarted;
    private int lastAttackTick = Integer.MIN_VALUE;
    private int lastLagAttackTick = Integer.MIN_VALUE;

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
        EntityLivingBase target = this.target();
        boolean recentAttack = aEg.thePlayer.ticksExisted - this.lastAttackTick <= 10;
        boolean eligible = target != null && (target.hurtTime > 2 || this.forceLag.wo() && recentAttack);
        boolean freshAttack = this.lastAttackTick != this.lastLagAttackTick;
        boolean shouldLag = this.shouldCrit() && eligible && (this.delaying || freshAttack);
        if (shouldLag && !this.delaying) {
            this.lagStarted = System.currentTimeMillis();
            this.lastLagAttackTick = this.lastAttackTick;
        }
        this.delaying = shouldLag;
        if (this.delaying && System.currentTimeMillis() - this.lagStarted >= this.lagDuration.wo().longValue()) {
            this.flush();
            this.delaying = false;
        }
        this.flushExpired();
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.delaying && event.dq() instanceof C03PacketPlayer) {
            event.setCancelled();
            this.queue.add(new HeldPacket(((C03PacketPlayer) (event.dq())), System.currentTimeMillis()));
        }
    };

    private boolean shouldCrit() {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.playerController.isHittingBlock
                || aEg.thePlayer.isOnLadder() || aEg.thePlayer.isInWater()
                || aEg.thePlayer.isPotionActive(Potion.blindness) || aEg.thePlayer.ridingEntity != null) {
            return false;
        }
        if (this.onlyWhileJumpKeyPressed.wo() && !aEg.thePlayer.movementInput.jump) {
            return false;
        }
        KillAura aura = this.e(KillAura.class);
        if (this.onlyWhileKillAuraTarget.wo() && (aura == null || !aura.isEnabled() || aura.jE == null)) {
            return false;
        }
        return aEg.thePlayer.onGround ? this.criticalsOnGround.wo() : this.criticalsInAir.wo();
    }

    private EntityLivingBase target() {
        if (aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit instanceof EntityLivingBase) {
            return ((EntityLivingBase) (aEg.objectMouseOver.entityHit));
        }
        KillAura aura = this.e(KillAura.class);
        return aura != null && aura.isEnabled() ? aura.jE : null;
    }

    private void flushExpired() {
        long now = System.currentTimeMillis();
        HeldPacket held;
        while ((held = this.queue.peek()) != null && now - held.queuedAt() >= this.lagDuration.wo().longValue()) {
            this.queue.poll();
            PacketUtil.sendNoEvent(held.packet());
        }
    }

    private void flush() {
        HeldPacket held;
        while ((held = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(held.packet());
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.queue.clear();
        this.delaying = false;
        this.lastAttackTick = Integer.MIN_VALUE;
        this.lastLagAttackTick = Integer.MIN_VALUE;
    };

    @Override
    public void onDisable() {
        this.flush();
        this.delaying = false;
    }
}