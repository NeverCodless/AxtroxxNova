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
import org.lwjgl.input.Mouse;

/**
 * AutoBlock Combat，移植自 Slinky（独立于已有 AutoBlock - Slinky）：
 * 持剑按条件格挡 MaxHoldTime tick 后松开，松手按 LagChance 扣发包 LagDuration tick；
 * 支持左右键/受击条件、Fake block animation（直接改 itemInUseCount）、攻击冲包、立即重格挡。
 */
@ModuleInfo(aliases = {"AutoBlock Combat - Slinky"}, description = "格挡+扣包+假动作（Slinky Combat 变体）", category = Category.COMBAT)
public final class AutoBlockCombatSlinky extends Module {

    private final NumberValue maxHoldTime = new NumberValue("Max Hold Time", this, 5.0, 0.0, 20.0, 1.0);
    private final NumberValue lagChance = new NumberValue("Lag Chance", this, 25.0, 0.0, 100.0, 1.0);
    private final NumberValue lagDuration = new NumberValue("Lag Duration", this, 2.0, 0.0, 10.0, 1.0);
    private final NumberValue maxHurtTime = new NumberValue("Max Hurt Time", this, 6.0, 0.0, 10.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 8.0, 0.1);
    private final BooleanValue requireLeft = new BooleanValue("Require left mouse", this, false);
    private final BooleanValue requireRight = new BooleanValue("Require right mouse", this, false);
    private final BooleanValue requireDamage = new BooleanValue("Require damage", this, false);
    private final BooleanValue fakeAnimation = new BooleanValue("Fake block animation", this, true);
    private final BooleanValue fakeRequireTarget = new BooleanValue("Fake animation require target", this, true);
    private final BooleanValue lagFlushAttack = new BooleanValue("Lag flush attack", this, true);
    private final BooleanValue lagReblock = new BooleanValue("Lag reblock", this, true);

    private final ConcurrentLinkedQueue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
    private boolean blocking;
    private boolean forced;
    private int held;
    private int cooldown;
    private volatile int lagTicks;
    private int animationCounter = 72000;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.release();
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        boolean conditions = this.holdingSword() && this.conditions() && this.targetInRange();
        if (!conditions) {
            this.release();
        } else if (this.blocking) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            this.held++;
            int limit = this.randomRound(this.maxHoldTime.wo().doubleValue());
            if (this.held >= limit) {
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
            if (this.lagReblock.wo()) {
                this.cooldown = 0;
            }
        }
        if (aEg.thePlayer.hurtTime == 10) {
            this.cooldown = 0;
        }
        if (this.fakeAnimation.wo() && conditions && (!this.fakeRequireTarget.wo() || this.targetInRange()) && !aEg.thePlayer.isUsingItem()) {
            this.animationCounter = Math.max(0, this.animationCounter - 1);
            aEg.thePlayer.itemInUseCount = this.animationCounter;
        } else {
            this.animationCounter = 72000;
            if (!aEg.thePlayer.isUsingItem()) {
                aEg.thePlayer.itemInUseCount = 0;
            }
        }
    };

    private boolean conditions() {
        if (this.requireLeft.wo() && !Mouse.isButtonDown(0)
                || this.requireRight.wo() && !Mouse.isButtonDown(1)) {
            return false;
        }
        if (this.requireDamage.wo() && aEg.thePlayer.hurtTime == 0) {
            return false;
        }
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

    private boolean holdingSword() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && held.getItem() instanceof ItemSword;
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
        if (aEg.thePlayer != null && !aEg.thePlayer.isUsingItem()) {
            aEg.thePlayer.itemInUseCount = 0;
        }
    }
}