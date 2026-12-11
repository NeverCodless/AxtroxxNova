package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import org.lwjgl.input.Mouse;

/**
 * AutoBlock Lag，移植自 RavenB4 AutoBlock 的包延迟分支：
 * 持剑附近有目标时按住右键格挡 MaxHold，松手后按 LagChance 暂存发包 LagDuration；
 * 攻击会立刻冲队列。与 AutoBlock - RavenB4（无扣包）、AutoBlock Combat/Lag - Slinky 独立。
 */
@ModuleInfo(aliases = {"AutoBlock Lag - RavenB4"}, description = "格挡+包延迟（RavenB4 变体）", category = Category.COMBAT)
public final class AutoBlockLagRavenB4 extends Module {

    private final NumberValue maxHold = new NumberValue("Max Hold", this, 500.0, 50.0, 2000.0, 50.0);
    private final NumberValue lagChance = new NumberValue("Lag Chance", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue lagDuration = new NumberValue("Lag Duration", this, 300.0, 0.0, 1000.0, 50.0);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 250.0, 0.0, 2000.0, 50.0);
    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 8.0, 0.1);
    private final BooleanValue ignoreMobs = new BooleanValue("Ignore mobs", this, true);
    private final BooleanValue ignoreTeammates = new BooleanValue("Ignore teammates", this, true);
    private final BooleanValue onlyWhileLeftClicking = new BooleanValue("Only while left clicking", this, false);

    private final ConcurrentLinkedQueue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
    private boolean holding;
    private boolean forced;
    private int holdTicks;
    private int lagTicks;
    private int cooldownTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.onlyWhileLeftClicking.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            this.release();
            return;
        }
        if (this.cooldownTicks > 0) {
            this.cooldownTicks--;
        }
        boolean conditions = this.holdingSword() && this.enemyInRange();
        if (!conditions) {
            this.release();
        } else if (this.holding) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            this.holdTicks--;
            if (this.holdTicks <= 0) {
                this.release();
                if (ThreadLocalRandom.current().nextDouble(100.0) < this.lagChance.wo().doubleValue()) {
                    this.lagTicks = Math.max(1, (int)Math.ceil(this.lagDuration.wo().doubleValue() / 50.0));
                }
            }
        } else if (this.lagTicks <= 0 && this.cooldownTicks == 0) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.holding = true;
            this.forced = true;
            this.holdTicks = Math.max(1, (int)Math.ceil(this.maxHold.wo().doubleValue() / 50.0));
        }
        if (this.lagTicks > 0 && --this.lagTicks == 0) {
            this.flush();
        }
        if (aEg.thePlayer.hurtTime == 10) {
            this.cooldownTicks = 0;
        }
    };

    private boolean holdingSword() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    private boolean enemyInRange() {
        double rangeSq = (this.range.wo().doubleValue() + 1.2) * (this.range.wo().doubleValue() + 1.2);
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > rangeSq || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || this.ignoreTeammates.wo() && TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (this.ignoreMobs.wo()) {
                continue;
            }
            if (aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
                return true;
            }
        }
        return false;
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
        this.flush();
        this.lagTicks = 0;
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
            this.cooldownTicks = Math.max(0, (int)Math.ceil(this.cooldown.wo().doubleValue() / 50.0));
        }
        this.holding = false;
        this.forced = false;
        this.holdTicks = 0;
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