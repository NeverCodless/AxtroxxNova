package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Displace，移植自 RavenB4：
 * 攻击前把视角偏转 Angle（Left/Right/Random/Void），让击退方向偏离目标正面；
 * Hide rotations 时把偏转期间的 C03 包排队 2 tick 再放行（不是直接丢包）。
 * Void 模式用目标四周最低方块面近似选边；Render arrow 画 600ms 方向箭头。
 */
@ModuleInfo(aliases = {"Displace - RavenB4"}, description = "偏转攻击方向击退（移植自 RavenB4）", category = Category.COMBAT)
public final class DisplaceRavenB4 extends Module {

    private static final class QueuedPacket {
        private final Packet<?> packet;

        private QueuedPacket(Packet<?> packet) {
            this.packet = packet;
        }

        public Packet<?> packet() {
            return this.packet;
        }

    

        @Override
        public boolean equals(Object other) {
            if (this == other) return true;
            if (!(other instanceof QueuedPacket)) return false;
            QueuedPacket that = (QueuedPacket) other;
            return java.util.Objects.equals(this.packet, that.packet);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hash(packet);
        }

        @Override
        public String toString() {
            return "QueuedPacket[" + "packet=" + this.packet + "]";
        }
    }

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Left")).add(new SubMode("Right")).add(new SubMode("Random")).add(new SubMode("Void"))
            .setDefault("Left");
    private final NumberValue angle = new NumberValue("Angle", this, 30.0, 0.0, 180.0, 1.0);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 0.5, 0.0, 5.0, 0.05);
    private final BooleanValue hideRotations = new BooleanValue("Hide rotations", this, true);
    private final BooleanValue onlyKnockbackItems = new BooleanValue("Only knockback items", this, false);
    private final BooleanValue overrideAttacks = new BooleanValue("Override attacks", this, true);
    private final BooleanValue playersOnly = new BooleanValue("Players only", this, false);
    private final BooleanValue renderArrow = new BooleanValue("Render arrow", this, true);
    private final BooleanValue manual = new BooleanValue("Manual", this, true);
    private final BooleanValue killAura = new BooleanValue("KillAura", this, true);

    private final ConcurrentLinkedQueue<QueuedPacket> queue = new ConcurrentLinkedQueue<>();
    private long lastAttack;
    private volatile int blinkTicks;
    private float savedYaw;
    private float savedPitch;
    private boolean rotated;
    private int lastSide = -1;
    private EntityLivingBase arrowTarget;
    private float arrowOffset;
    private long arrowAt;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !this.manual.wo()) {
            return;
        }
        EntityLivingBase target = event.getLiving();
        if (target == null || target.isDead) {
            return;
        }
        if (this.canDisplace(target, true, true)) {
            this.trigger(target);
        } else if (this.overrideAttacks.wo() && this.canDisplace(target, false, false)) {
            event.setCancelled();
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.rotated) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
            this.rotated = false;
        }
        if (this.blinkTicks > 0 && --this.blinkTicks == 0) {
            this.flushQueue();
        }
        if (this.killAura.wo()) {
            KillAura aura = this.e(KillAura.class);
            if (aura != null && aura.isEnabled() && aura.jE != null && this.canDisplace(aura.jE, true, true)) {
                this.trigger(aura.jE);
            }
        }
    };

    private void trigger(EntityLivingBase target) {
        float offset = this.computeOffset(target);
        this.savedYaw = aEg.thePlayer.pl;
        this.savedPitch = aEg.thePlayer.rotationPitch;
        aEg.thePlayer.pl = MathHelper.wrapAngleTo180_float(this.savedYaw + offset);
        this.rotated = true;
        this.lastAttack = System.currentTimeMillis();
        this.arrowTarget = target;
        this.arrowOffset = offset;
        this.arrowAt = System.currentTimeMillis();
        if (this.hideRotations.wo()) {
            this.blinkTicks = 2;
        }
    }

    private boolean canDisplace(EntityLivingBase target, boolean hurt, boolean cooldown) {
        if (this.playersOnly.wo() && !(target instanceof EntityPlayer)) {
            return false;
        }
        if (hurt && target.hurtTime > 0) {
            return false;
        }
        int knockback = EnchantmentHelper.getKnockbackModifier(aEg.thePlayer);
        if (!aEg.thePlayer.isSprinting() && knockback == 0) {
            return false;
        }
        if (this.onlyKnockbackItems.wo() && knockback == 0) {
            return false;
        }
        return !cooldown || System.currentTimeMillis() - this.lastAttack >= this.cooldown.wo().longValue() * 1000L - 20L;
    }

    private float computeOffset(EntityLivingBase target) {
        String current = this.mode.wo().getName();
        float offset = this.angle.wo().floatValue();
        if ("Left".equals(current) || "Random".equals(current) && ThreadLocalRandom.current().nextBoolean()) {
            offset = -offset;
        } else if ("Void".equals(current)) {
            int side = this.lowestSide(target);
            if (side != -1) {
                this.lastSide = side;
                offset = side == 0 ? -offset : offset;
            }
        }
        return offset + ThreadLocalRandom.current().nextFloat() * 10.0F - 5.0F;
    }

    private int lowestSide(EntityLivingBase target) {
        BlockPos base = new BlockPos(target.posX, target.posY - 1, target.posZ);
        int[] dx = {-1, 1, 0, 0};
        int[] dz = {0, 0, -1, 1};
        int best = -1;
        double lowest = Double.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            if (i == this.lastSide) {
                continue;
            }
            BlockPos pos = base.add(dx[i], 0, dz[i]);
            if (!aEg.theWorld.isAirBlock(pos)) {
                continue;
            }
            int y = pos.getY();
            while (y > 0 && aEg.theWorld.isAirBlock(new BlockPos(pos.getX(), y - 1, pos.getZ()))) {
                y--;
            }
            if (y < lowest) {
                lowest = y;
                best = i;
            }
        }
        return best;
    }

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer != null && this.rotated) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
            this.rotated = false;
        }
    };

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.blinkTicks > 0 && event.dq() instanceof C03PacketPlayer) {
            event.setCancelled();
            this.queue.add(new QueuedPacket(((C03PacketPlayer) (event.dq()))));
        }
    };

    private void flushQueue() {
        QueuedPacket held;
        while ((held = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(held.packet());
        }
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (!this.renderArrow.wo() || this.arrowTarget == null || aEg.thePlayer == null) {
            return;
        }
        long elapsed = System.currentTimeMillis() - this.arrowAt;
        if (elapsed > 600L) {
            this.arrowTarget = null;
            return;
        }
        double alpha = 1.0 - elapsed / 600.0;
        double x = this.arrowTarget.posX - aEg.getRenderManager().viewerPosX;
        double y = this.arrowTarget.posY + 1.2 - aEg.getRenderManager().viewerPosY;
        double z = this.arrowTarget.posZ - aEg.getRenderManager().viewerPosZ;
        double radians = Math.toRadians(aEg.thePlayer.pl + this.arrowOffset);
        double dx = -Math.sin(radians);
        double dz = Math.cos(radians);
        GlStateManager.pushMatrix();
        GlStateManager.disableTexture2D();
        GlStateManager.disableDepth();
        GlStateManager.enableBlend();
        GL11.glColor4f(1.0F, 1.0F, 1.0F, (float)alpha);
        GL11.glLineWidth(2.0F);
        GL11.glBegin(GL11.GL_LINES);
        GL11.glVertex3d(x, y, z);
        GL11.glVertex3d(x + dx * 2.0, y, z + dz * 2.0);
        GL11.glEnd();
        GlStateManager.enableTexture2D();
        GlStateManager.enableDepth();
        GlStateManager.disableBlend();
        GlStateManager.popMatrix();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.resetState();

    @Override
    public void onDisable() {
        this.resetState();
    }

    private void resetState() {
        if (this.rotated && aEg.thePlayer != null) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
        }
        this.rotated = false;
        this.blinkTicks = 0;
        this.flushQueue();
        this.arrowTarget = null;
    }
}