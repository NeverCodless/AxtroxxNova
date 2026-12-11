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
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;

/**
 * AutoBlock Lag，移植自 Slinky auto_block 的扣包部分：
 * 持剑格挡 MaxHoldTime 后松手，按 LagChance 扣住后续发包 LagDuration tick；不含假动画。
 * 与 AutoBlock - Slinky、AutoBlock Combat - Slinky、AutoBlock Fake - RavenB4 独立。
 */
@ModuleInfo(aliases = {"AutoBlock Lag - Slinky"}, description = "格挡+扣包（Slinky Lag 变体）", category = Category.COMBAT)
public final class AutoBlockLagSlinky extends Module {

    private final NumberValue maxHoldTime = new NumberValue("Max Hold Time", this, 5.0, 0.0, 20.0, 1.0);
    private final NumberValue lagChance = new NumberValue("Lag Chance", this, 25.0, 0.0, 100.0, 1.0);
    private final NumberValue lagDuration = new NumberValue("Lag Duration", this, 2.0, 0.0, 10.0, 1.0);
    private final NumberValue maxHurtTime = new NumberValue("Max Hurt Time", this, 6.0, 0.0, 10.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 8.0, 0.1);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, true);
    private final BooleanValue lagFlushAttack = new BooleanValue("Lag flush attack", this, true);

    private final ConcurrentLinkedQueue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
    private boolean blocking;
    private boolean forced;
    private int held;
    private int cooldown;
    private volatile int lagTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.release();
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        boolean conditions = this.holdingSword() && this.hurtOk() && (!this.requireTarget.wo() || this.targetInRange());
        if (!conditions) {
            this.release();
        } else if (this.blocking) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            this.held++;
            if (this.held >= this.randomRound(this.maxHoldTime.wo().doubleValue())) {
                this.release();
                if (ThreadLocalRandom.current().nextDouble(100.0) < this.lagChance.wo().doubleValue()) {
                    this.lagTicks = Math.max(1, (int)Math.round(this.lagDuration.wo().doubleValue()));
                }
            }
        } else if (this.cooldown == 0) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.blocking = true;
            this.forced = true;
            this.held = 0;
            this.cooldown = 10;
            this.lagTicks = 0;
        }
        if (this.lagTicks > 0 && --this.lagTicks == 0) {
            this.flush();
            this.cooldown = 0;
        }
        if (aEg.thePlayer.hurtTime == 10) {
            this.cooldown = 0;
        }
    };

    private boolean holdingSword() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemSword;
    }

    private boolean hurtOk() {
        return aEg.thePlayer.hurtTime <= this.randomRound(this.maxHurtTime.wo().doubleValue());
    }

    private boolean targetInRange() {
        KillAura aura = this.e(KillAura.class);
        if (aura != null && aura.isEnabled() && aura.jE != null) {
            return aura.jE.getDistanceSqToEntity(aEg.thePlayer) <= this.range.wo().doubleValue() * this.range.wo().doubleValue();
        }
        double rangeSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityLivingBase && ((EntityLivingBase) (entity)) != aEg.thePlayer && !((EntityLivingBase) (entity)).isDead
                    && ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) <= rangeSq) {
                return true;
            }
        }
        return false;
    }

    private int randomRound(double value) {
        int whole = (int)value;
        return whole + (ThreadLocalRandom.current().nextDouble() < value - whole ? 1 : 0);
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.lagTicks > 0) {
            event.setCancelled();
            this.queue.add(event.dq());
        }
    };

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (this.lagFlushAttack.wo()) {
            this.flush();
            this.lagTicks = 0;
        }
    };

    private void flush() {
        Packet<?> packet;
        while ((packet = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(packet);
        }
    }

    private void release() {
        if (this.forced && aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
        }
        this.blocking = false;
        this.forced = false;
        this.held = 0;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.release();
        this.flush();
        this.lagTicks = 0;
    };

    @Override
    public void onDisable() {
        this.release();
        this.flush();
        this.lagTicks = 0;
    }
}