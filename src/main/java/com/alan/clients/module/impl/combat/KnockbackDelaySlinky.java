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
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.MathHelper;

/**
 * KnockbackDelay，移植自 Slinky C++：
 * 条件满足时把自己的 S12 及后续收包暂存 Max delay ms；Require air 则在空中从批次首包开始暂存。
 * 目标距离、武器、鼠标、前方玩家、概率过滤保留；随机 walk 概率简化为每 tick 独立随机。
 */
@ModuleInfo(aliases = {"KnockbackDelay - Slinky"}, description = "延迟承受击退（移植自 Slinky）", category = Category.COMBAT)
public final class KnockbackDelaySlinky extends Module {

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

    private final NumberValue maxDelay = new NumberValue("Max delay", this, 300.0, 0.0, 1000.0, 10.0);
    private final BooleanValue requireAir = new BooleanValue("Require air", this, false);
    private final NumberValue range = new NumberValue("Range", this, 6.0, 1.0, 10.0, 0.1);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse", this, true);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, true);
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean allowed;
    private volatile boolean holding;
    private volatile long deadline;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.allowed = false;
            return;
        }
        this.allowed = this.conditionsMet();
        if (this.holding && System.currentTimeMillis() >= this.deadline) {
            this.flush();
        }
    };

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
        boolean ownVelocity = packet instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (packet)).getEntityID() == aEg.thePlayer.getEntityId();
        boolean start = this.allowed && (ownVelocity || this.requireAir.wo() && !aEg.thePlayer.onGround);
        if (!start || this.maxDelay.wo().longValue() <= 0L) {
            return;
        }
        this.holding = true;
        this.deadline = System.currentTimeMillis() + this.maxDelay.wo().longValue();
        event.setCancelled(true);
        this.queue.add(new HeldPacket(packet));
    };

    private boolean conditionsMet() {
        if (this.requireAir.wo() && aEg.thePlayer.onGround) {
            return false;
        }
        EntityPlayer target = this.target();
        if (target == null) {
            return false;
        }
        double dx = target.posX - aEg.thePlayer.posX;
        double dy = target.posY - aEg.thePlayer.posY;
        double dz = target.posZ - aEg.thePlayer.posZ;
        if (dx * dx + dy * dy + dz * dz > this.range.wo().doubleValue() * this.range.wo().doubleValue()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        if (this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            return false;
        }
        if (this.requireTarget.wo()) {
            float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) > 90.0F) {
                return false;
            }
        }
        return ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue();
    }

    private EntityPlayer target() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE instanceof EntityPlayer) {
            return ((EntityPlayer) (aura.jE));
        }
        EntityPlayer best = null;
        double bestSq = Double.MAX_VALUE;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (((EntityPlayer) (aura.jE)) == aEg.thePlayer || ((EntityPlayer) (aura.jE)).isDead) {
                continue;
            }
            double dx = ((EntityPlayer) (aura.jE)).posX - aEg.thePlayer.posX;
            double dy = ((EntityPlayer) (aura.jE)).posY - aEg.thePlayer.posY;
            double dz = ((EntityPlayer) (aura.jE)).posZ - aEg.thePlayer.posZ;
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < bestSq) {
                bestSq = distance;
                best = ((EntityPlayer) (aura.jE));
            }
        }
        return best;
    }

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
        this.allowed = false;
    }
}