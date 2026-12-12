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
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.util.MovingObjectPosition;

/**
 * Criticals，移植自 Augustus：
 * NoGround 把下一张 C03 的 onGround 改 false 并可加 Floating Y；Packet 在攻击时补 6e-15 位置包 + C03(false)；
 * Lag 在目标受伤未结束时扣住 C03，到 LagDuration 后放行。OnlyOnHit/跳跃键/KillAura/地面/空中过滤保留。
 */
@ModuleInfo(aliases = {"Criticals - Augustus"}, description = "暴击模式集（移植自 Augustus）", category = Category.COMBAT)
public final class CriticalsAugustus extends Module {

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

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("NoGround")).add(new SubMode("Packet")).add(new SubMode("Lag")).setDefault("NoGround");
    private final BooleanValue onlyWhileJumpKeyPressed = new BooleanValue("Only while jump key pressed", this, false);
    private final BooleanValue onlyWhileKillAuraTarget = new BooleanValue("Only while KillAura target", this, false);
    private final BooleanValue criticalsInAir = new BooleanValue("Criticals in air", this, true);
    private final BooleanValue criticalsOnGround = new BooleanValue("Criticals on ground", this, true);
    private final BooleanValue onlyOnHit = new BooleanValue("Only on hit", this, false);
    private final NumberValue floating = new NumberValue("Floating", this, 0.0, 0.0, 1.0, 0.01);
    private final NumberValue lagDuration = new NumberValue("Lag Duration", this, 200.0, 0.0, 400.0, 10.0);
    private final BooleanValue forceLag = new BooleanValue("Force Lag", this, true);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean pendingAttack;
    private boolean delaying;
    private long lagStarted;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.pendingAttack = true;
        if ("Packet".equals(this.mode.wo().getName()) && this.shouldCrit()) {
            PacketUtil.sendNoEvent(new C03PacketPlayer.C04PacketPlayerPosition(
                    aEg.thePlayer.posX, aEg.thePlayer.posY + 6.0E-15, aEg.thePlayer.posZ, false));
            PacketUtil.sendNoEvent(new C03PacketPlayer(false));
            this.pendingAttack = false;
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (!(event.dq() instanceof C03PacketPlayer)) {
            return;
        }
        if ("NoGround".equals(this.mode.wo().getName()) && this.shouldCrit()
                && (!this.onlyOnHit.wo() || this.pendingAttack)) {
            ((C03PacketPlayer) (event.dq())).setOnGround(false);
            if (this.floating.wo().doubleValue() != 0.0) {
                ((C03PacketPlayer) (event.dq())).setY(((C03PacketPlayer) (event.dq())).getY() + this.floating.wo().doubleValue());
            }
            this.pendingAttack = false;
        } else if ("Lag".equals(this.mode.wo().getName()) && this.delaying) {
            event.setCancelled();
            this.queue.add(new HeldPacket(((C03PacketPlayer) (event.dq())), System.currentTimeMillis()));
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if ("Lag".equals(this.mode.wo().getName())) {
            EntityLivingBase target = this.target();
            boolean shouldLag = this.shouldCrit() && target != null
                    && (target.hurtTime > 2 || this.forceLag.wo());
            if (shouldLag && !this.delaying) {
                this.lagStarted = System.currentTimeMillis();
            }
            this.delaying = shouldLag;
            if (this.delaying && System.currentTimeMillis() - this.lagStarted >= this.lagDuration.wo().longValue()) {
                this.flush();
                this.delaying = false;
            }
        }
        this.flushExpired();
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
        if (aEg.thePlayer.onGround) {
            return this.criticalsOnGround.wo();
        }
        return this.criticalsInAir.wo();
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
        this.pendingAttack = false;
    };

    @Override
    public void onDisable() {
        this.flush();
        this.delaying = false;
        this.pendingAttack = false;
    }
}