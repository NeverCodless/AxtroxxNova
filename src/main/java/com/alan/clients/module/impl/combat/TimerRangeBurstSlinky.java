package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.util.MovingObjectPosition;

/**
 * TimerRange Burst，移植自 Slinky timer_range 的 mode 1：
 * 先冻结 timer 并暂存发包，冻结结束后一次性补 tick 并攻击。
 * 与 TimerRange - Slinky（双模式）、TimerRange Freeze - Slinky 独立。
 */
@ModuleInfo(aliases = {"TimerRange Burst - Slinky"}, description = "Burst then freeze 突进（Slinky 变体）", category = Category.COMBAT)
public final class TimerRangeBurstSlinky extends Module {

    private final BooleanValue requireMousePressed = new BooleanValue("Require mouse pressed", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireNotUsingItem = new BooleanValue("Require not using item", this, true);
    private final NumberValue maxTicks = new NumberValue("Max Ticks", this, 10.0, 1.0, 20.0, 1.0);
    private final NumberValue minRange = new NumberValue("Min Range", this, 1.5, 0.5, 4.0, 0.1);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 1.0, 0.0, 5.0, 0.1);

    private final ConcurrentLinkedQueue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
    private volatile boolean holdingPackets;
    private boolean timerModified;
    private long freezeEndAt;
    private double freezeTimeLeft;
    private int plannedTicks;
    private int burstTicks;
    private long lastFrameNanos;
    private long cooldownUntil;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.timerModified && System.currentTimeMillis() >= this.freezeEndAt) {
            this.endFreeze();
            return;
        }
        if (this.burstTicks > 0) {
            if (aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                    && aEg.objectMouseOver.entityHit instanceof EntityLivingBase) {
                aEg.playerController.attackEntity(aEg.thePlayer, ((EntityLivingBase) (aEg.objectMouseOver.entityHit)));
            }
            this.burstTicks--;
            return;
        }
        if (this.timerModified || System.currentTimeMillis() < this.cooldownUntil) {
            return;
        }
        EntityLivingBase target = this.target();
        if (target == null || this.distanceSquared(target) < 3.0 || !aEg.thePlayer.onGround
                || target.hurtTime > 1 || aEg.thePlayer.motionY > 0.0 || aEg.gameSettings.keyBindJump.isKeyDown()
                || this.requireMousePressed.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.requireNotUsingItem.wo() && aEg.thePlayer.isUsingItem()
                || this.requireWeapon.wo() && !this.holdingWeapon()
                || !aEg.thePlayer.canEntityBeSeen(target)
                || aEg.thePlayer.movementInput.moveForward <= 0.0F) {
            return;
        }
        double speed = Math.sqrt(aEg.thePlayer.motionX * aEg.thePlayer.motionX + aEg.thePlayer.motionZ * aEg.thePlayer.motionZ) + 0.28;
        double distance = Math.sqrt(this.distanceSquared(target));
        int ticks = (int)Math.ceil(Math.max(0.0, distance - this.minRange.wo().doubleValue()) / Math.max(0.05, speed));
        if (ticks <= 0 || ticks > this.maxTicks.wo().intValue()) {
            return;
        }
        this.plannedTicks = ticks;
        this.cooldownUntil = System.currentTimeMillis() + (long)(this.cooldown.wo().doubleValue() * 1000.0);
        aEg.timer.dzD = 0.0F;
        this.timerModified = true;
        this.holdingPackets = true;
        this.freezeTimeLeft = Math.max(0.05, ticks * 0.05);
        this.freezeEndAt = System.currentTimeMillis() + Math.max(50L, ticks * 50L);
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        long now = System.nanoTime();
        if (this.lastFrameNanos != 0L && this.timerModified) {
            this.freezeTimeLeft -= (now - this.lastFrameNanos) / 1.0E9;
            if (this.freezeTimeLeft <= 0.0) {
                this.endFreeze();
            }
        }
        this.lastFrameNanos = now;
    };

    private void endFreeze() {
        if (aEg.thePlayer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.timerModified = false;
        this.holdingPackets = false;
        Packet<?> packet;
        while ((packet = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(packet);
        }
        aEg.timer.dzE += this.plannedTicks;
        this.burstTicks = this.plannedTicks;
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.holdingPackets) {
            event.setCancelled();
            this.queue.add(event.dq());
        }
    };

    private EntityLivingBase target() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return aura.jE;
        }
        return aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit instanceof EntityLivingBase ? ((EntityLivingBase) (aEg.objectMouseOver.entityHit)) : null;
    }

    private double distanceSquared(EntityLivingBase target) {
        double dx = target.posX - aEg.thePlayer.posX;
        double dy = target.posY - aEg.thePlayer.posY;
        double dz = target.posZ - aEg.thePlayer.posZ;
        return dx * dx + dy * dy + dz * dz;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
        // 关闭时必须把全局 timer 倍率复位，否则会永久沿用本模块最后一次写入的档位
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
    }

    private void reset() {
        if (this.timerModified && aEg.thePlayer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.timerModified = false;
        this.holdingPackets = false;
        this.burstTicks = 0;
        this.plannedTicks = 0;
        this.cooldownUntil = 0L;
        this.lastFrameNanos = 0L;
        Packet<?> packet;
        while ((packet = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(packet);
        }
    }
}