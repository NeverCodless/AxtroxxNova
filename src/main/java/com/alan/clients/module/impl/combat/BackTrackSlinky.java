package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S06PacketUpdateHealth;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.opengl.GL11;

/**
 * BackTrack，移植自 Slinky C++：
 * 最近 20 tick 攻击过、目标在 Min/Max range 且可受伤时，暂存后续收包 Delay ms；
 * 血量/音效立即放行，自己受击或服务器回位时停止并冲队列。可画目标开始回溯时的位置框。
 * 源按目标移动包累积真实位置的逻辑简化为整批收包延迟。
 */
@ModuleInfo(aliases = {"BackTrack - Slinky"}, description = "延迟目标移动（移植自 Slinky）", category = Category.COMBAT)
public final class BackTrackSlinky extends Module {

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

    private final NumberValue delay = new NumberValue("Delay", this, 300.0, 0.0, 1000.0, 10.0);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 5.0, 0.0, 20.0, 1.0);
    private final NumberValue maxTargetHurtTime = new NumberValue("Max target hurt time", this, 10.0, 0.0, 10.0, 1.0);
    private final NumberValue minRange = new NumberValue("Min range", this, 3.0, 1.0, 6.0, 0.1);
    private final NumberValue maxRange = new NumberValue("Max range", this, 6.0, 3.0, 10.0, 0.1);
    private final BooleanValue requireMousePressed = new BooleanValue("Require mouse pressed", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue disableOnHit = new BooleanValue("Disable on hit", this, true);
    private final BooleanValue renderRemotePos = new BooleanValue("Render remote pos", this, true);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean active;
    private volatile boolean flushRequested;
    private int targetId;
    private int cooldownTicks;
    private double snapshotX;
    private double snapshotY;
    private double snapshotZ;
    private boolean haveSnapshot;
    private int lastAttackTick = Integer.MIN_VALUE;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.getLiving() != null && aEg.thePlayer != null) {
            this.targetId = event.getLiving().getEntityId();
            this.lastAttackTick = aEg.thePlayer.ticksExisted;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.active = false;
            return;
        }
        if (this.cooldownTicks > 0 && --this.cooldownTicks == 0) {
            this.active = false;
        }
        EntityLivingBase target = this.target();
        boolean should = this.cooldownTicks == 0 && this.shouldBacktrack(target);
        if (should) {
            if (!this.active) {
                this.snapshotX = target.posX;
                this.snapshotY = target.posY;
                this.snapshotZ = target.posZ;
                this.haveSnapshot = true;
            }
            this.targetId = target.getEntityId();
            this.active = true;
        } else if (this.active) {
            this.active = false;
            this.cooldownTicks = this.cooldown.wo().intValue();
            this.flushRequested = true;
            this.haveSnapshot = false;
        }
        long now = System.currentTimeMillis();
        HeldPacket held;
        while ((held = this.queue.peek()) != null && now - held.queuedAt() >= this.delay.wo().longValue()) {
            this.queue.poll();
            PacketUtil.receiveNoEvent(held.packet());
        }
        if (this.flushRequested) {
            this.flushRequested = false;
            this.flush();
        }
    };

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        Packet<?> packet = event.getPacket();
        if (!this.active) {
            return;
        }
        if (packet instanceof S06PacketUpdateHealth || packet instanceof S29PacketSoundEffect) {
            return;
        }
        boolean stop = packet instanceof S08PacketPlayerPosLook
                || this.disableOnHit.wo() && packet instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (packet)).getEntityID() == aEg.thePlayer.getEntityId();
        if (stop) {
            this.active = false;
            this.flushRequested = true;
            return;
        }
        event.setCancelled(true);
        this.queue.add(new HeldPacket(packet, System.currentTimeMillis()));
    };

    private boolean shouldBacktrack(EntityLivingBase target) {
        if (target == null || target.isDead || target.hurtTime > this.maxTargetHurtTime.wo().intValue()
                || aEg.thePlayer.ticksExisted - this.lastAttackTick > 20
                || this.requireMousePressed.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.requireWeapon.wo() && !this.holdingWeapon()) {
            return false;
        }
        double distance = aEg.thePlayer.getDistanceToEntity(target);
        return distance >= this.minRange.wo().doubleValue() && distance <= this.maxRange.wo().doubleValue();
    }

    private EntityLivingBase target() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return aura.jE;
        }
        return aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit instanceof EntityLivingBase ? ((EntityLivingBase) (aEg.objectMouseOver.entityHit)) : null;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    private void flush() {
        HeldPacket held;
        while ((held = this.queue.poll()) != null) {
            PacketUtil.receiveNoEvent(held.packet());
        }
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (!this.renderRemotePos.wo() || !this.haveSnapshot || aEg.thePlayer == null) {
            return;
        }
        double x = this.snapshotX - aEg.getRenderManager().viewerPosX;
        double y = this.snapshotY - aEg.getRenderManager().viewerPosY;
        double z = this.snapshotZ - aEg.getRenderManager().viewerPosZ;
        AxisAlignedBB box = new AxisAlignedBB(x - 0.3, y, z - 0.3, x + 0.3, y + 2.0, z + 0.3);
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GL11.glColor4f(1.0F, 0.4F, 0.1F, 0.8F);
        GL11.glBegin(GL11.GL_LINES);
        vertex(box.minX, box.minY, box.minZ, box.maxX, box.minY, box.minZ);
        vertex(box.minX, box.minY, box.maxZ, box.maxX, box.minY, box.maxZ);
        vertex(box.minX, box.maxY, box.minZ, box.maxX, box.maxY, box.minZ);
        vertex(box.minX, box.maxY, box.maxZ, box.maxX, box.maxY, box.maxZ);
        vertex(box.minX, box.minY, box.minZ, box.minX, box.maxY, box.minZ);
        vertex(box.maxX, box.minY, box.minZ, box.maxX, box.maxY, box.minZ);
        vertex(box.minX, box.minY, box.maxZ, box.minX, box.maxY, box.maxZ);
        vertex(box.maxX, box.minY, box.maxZ, box.maxX, box.maxY, box.maxZ);
        vertex(box.minX, box.minY, box.minZ, box.minX, box.minY, box.maxZ);
        vertex(box.maxX, box.minY, box.minZ, box.maxX, box.minY, box.maxZ);
        vertex(box.minX, box.maxY, box.minZ, box.minX, box.maxY, box.maxZ);
        vertex(box.maxX, box.maxY, box.minZ, box.maxX, box.maxY, box.maxZ);
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    private void vertex(double x1, double y1, double z1, double x2, double y2, double z2) {
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x2, y2, z2);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.queue.clear();
        this.active = false;
        this.haveSnapshot = false;
    };

    @Override
    public void onDisable() {
        this.flush();
        this.active = false;
        this.haveSnapshot = false;
    }
}