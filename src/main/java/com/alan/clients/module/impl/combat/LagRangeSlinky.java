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
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.AxisAlignedBB;
import org.lwjgl.opengl.GL11;

/**
 * LagRange，移植自 Slinky C++：
 * 目标在随机 10–15 格内且自己持武器接近时，暂存发包 Delay ms；攻击/停止疾跑/喷溅药水立即冲队列。
 * 记录最后一个真正发出去的 C03 位置，可在第三人称画服务端位置框。
 */
@ModuleInfo(aliases = {"LagRange - Slinky"}, description = "接近时假延迟（移植自 Slinky）", category = Category.COMBAT)
public final class LagRangeSlinky extends Module {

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
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue flushSplashPotion = new BooleanValue("Flush splash potion", this, true);
    private final BooleanValue flushSprintReset = new BooleanValue("Flush sprint reset", this, true);
    private final BooleanValue renderRemotePos = new BooleanValue("Render remote pos", this, true);

    private final ConcurrentLinkedQueue<HeldPacket> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean active;
    private volatile boolean movedCloser;
    private volatile boolean releaseOnAttack;
    private volatile boolean flushRequested;
    private volatile boolean justReleased;
    private volatile boolean wasSprinting;
    private int splashPause;
    private double targetX;
    private double targetZ;
    private volatile double lastSentX;
    private double lastSentY;
    private volatile double lastSentZ;
    private volatile boolean haveLastSent;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        EntityLivingBase target = event.getLiving();
        if (target != null && target.hurtTime < 5) {
            this.releaseOnAttack = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.active = false;
            return;
        }
        if (this.splashPause > 0) {
            this.splashPause--;
        }
        if (this.flushSplashPotion.wo() && this.holdingSplashPotion()) {
            this.splashPause = 15;
        }
        if (this.flushSprintReset.wo() && this.wasSprinting && !aEg.thePlayer.isSprinting()) {
            this.flushRequested = true;
        }
        this.wasSprinting = aEg.thePlayer.isSprinting();
        EntityLivingBase target = this.target();
        boolean ready = target != null && this.splashPause == 0
                && (!this.requireWeapon.wo() || this.holdingWeapon());
        if (ready) {
            double max = 10.0 + ThreadLocalRandom.current().nextDouble() * 5.0;
            double dx = target.posX - aEg.thePlayer.posX;
            double dz = target.posZ - aEg.thePlayer.posZ;
            this.active = dx * dx + dz * dz <= max * max;
            this.targetX = target.posX;
            this.targetZ = target.posZ;
            if (this.haveLastSent) {
                double oldDistance = squaredDistance(this.targetX, this.targetZ, this.lastSentX, this.lastSentZ);
                double newDistance = squaredDistance(this.targetX, this.targetZ, aEg.thePlayer.posX, aEg.thePlayer.posZ);
                this.movedCloser = newDistance < oldDistance;
            }
        } else {
            this.active = false;
        }
        long now = System.currentTimeMillis();
        HeldPacket held;
        while ((held = this.queue.peek()) != null && now - held.queuedAt() >= this.delay.wo().longValue()) {
            this.queue.poll();
            PacketUtil.sendNoEvent(held.packet());
        }
        if (this.flushRequested) {
            this.flushRequested = false;
            this.flush();
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        Packet<?> packet = event.dq();
        if (packet instanceof C02PacketUseEntity && ((C02PacketUseEntity) (packet)).getAction() == C02PacketUseEntity.Action.ATTACK && this.releaseOnAttack) {
            this.releaseOnAttack = false;
            this.flushRequested = true;
            this.justReleased = true;
            return;
        }
        if (packet instanceof C0BPacketEntityAction && ((C0BPacketEntityAction) (packet)).getAction() == C0BPacketEntityAction.Action.STOP_SPRINTING
                && this.flushSprintReset.wo()) {
            this.flushRequested = true;
            this.justReleased = true;
            return;
        }
        if (this.active && this.movedCloser && !this.justReleased) {
            event.setCancelled();
            this.queue.add(new HeldPacket(packet, System.currentTimeMillis()));
            return;
        }
        if (packet instanceof C03PacketPlayer && ((C03PacketPlayer) (packet)).isMoving()) {
            this.lastSentX = ((C03PacketPlayer) (packet)).getX();
            this.lastSentY = ((C03PacketPlayer) (packet)).getY();
            this.lastSentZ = ((C03PacketPlayer) (packet)).getZ();
            this.haveLastSent = true;
            this.justReleased = false;
        }
    };

    private EntityLivingBase target() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return aura.jE;
        }
        EntityLivingBase best = null;
        double bestSq = 225.0;
        for (net.minecraft.entity.Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityLivingBase && ((EntityLivingBase) (entity)) != aEg.thePlayer && !((EntityLivingBase) (entity)).isDead) {
                double dx = ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX;
                double dz = ((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ;
                double distance = dx * dx + dz * dz;
                if (distance < bestSq) {
                    bestSq = distance;
                    best = ((EntityLivingBase) (entity));
                }
            }
        }
        return best;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    private boolean holdingSplashPotion() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() == Items.potionitem && (held.getMetadata() & 0x4000) != 0;
    }

    private double squaredDistance(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2;
        double dz = z1 - z2;
        return dx * dx + dz * dz;
    }

    private void flush() {
        HeldPacket held;
        while ((held = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(held.packet());
        }
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (!this.renderRemotePos.wo() || !this.haveLastSent || aEg.thePlayer == null || aEg.gameSettings.thirdPersonView == 0) {
            return;
        }
        double x = this.lastSentX - aEg.getRenderManager().viewerPosX;
        double y = this.lastSentY - aEg.getRenderManager().viewerPosY;
        double z = this.lastSentZ - aEg.getRenderManager().viewerPosZ;
        AxisAlignedBB box = new AxisAlignedBB(x - 0.3, y, z - 0.3, x + 0.3, y + 2.0, z + 0.3);
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GL11.glColor4f(0.2F, 0.8F, 1.0F, 0.8F);
        GL11.glBegin(GL11.GL_LINES);
        edge(box, 0); edge(box, 1); edge(box, 2); edge(box, 3);
        edge(box, 4); edge(box, 5); edge(box, 6); edge(box, 7);
        edge(box, 8); edge(box, 9); edge(box, 10); edge(box, 11);
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    private void edge(AxisAlignedBB b, int index) {
        switch (index) {
            case 0: line(b.minX, b.minY, b.minZ, b.maxX, b.minY, b.minZ); break;
            case 1: line(b.minX, b.minY, b.maxZ, b.maxX, b.minY, b.maxZ); break;
            case 2: line(b.minX, b.maxY, b.minZ, b.maxX, b.maxY, b.minZ); break;
            case 3: line(b.minX, b.maxY, b.maxZ, b.maxX, b.maxY, b.maxZ); break;
            case 4: line(b.minX, b.minY, b.minZ, b.minX, b.maxY, b.minZ); break;
            case 5: line(b.maxX, b.minY, b.minZ, b.maxX, b.maxY, b.minZ); break;
            case 6: line(b.minX, b.minY, b.maxZ, b.minX, b.maxY, b.maxZ); break;
            case 7: line(b.maxX, b.minY, b.maxZ, b.maxX, b.maxY, b.maxZ); break;
            case 8: line(b.minX, b.minY, b.minZ, b.minX, b.minY, b.maxZ); break;
            case 9: line(b.maxX, b.minY, b.minZ, b.maxX, b.minY, b.maxZ); break;
            case 10: line(b.minX, b.maxY, b.minZ, b.minX, b.maxY, b.maxZ); break;
            default: line(b.maxX, b.maxY, b.minZ, b.maxX, b.maxY, b.maxZ); break;
        }
    }

    private void line(double x1, double y1, double z1, double x2, double y2, double z2) {
        GL11.glVertex3d(x1, y1, z1);
        GL11.glVertex3d(x2, y2, z2);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.queue.clear();
        this.active = false;
        this.haveLastSent = false;
    };

    @Override
    public void onDisable() {
        this.flush();
        this.active = false;
        this.haveLastSent = false;
    }
}