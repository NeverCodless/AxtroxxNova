package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.MathHelper;
import org.lwjgl.input.Mouse;

/**
 * AutoBlock，移植自 RavenB4：
 * 附近有可攻击目标且持剑时自动按住右键格挡 MaxHoldDuration，受击/目标失效立即松手，
 * 之后按 Cooldown 冷却。支持随机时长、目标/左右键条件、移动/队伍/好友/机器人过滤。
 * 源的 PacketQueue 延迟格挡包未复刻。
 */
@ModuleInfo(aliases = {"AutoBlock - RavenB4"}, description = "自动格挡（移植自 RavenB4）", category = Category.COMBAT)
public final class AutoBlockRavenB4 extends Module {

    private final NumberValue maxHurtTime = new NumberValue("Max hurt time", this, 500.0, 0.0, 1000.0, 50.0);
    private final NumberValue maxHoldDuration = new NumberValue("Max hold duration", this, 500.0, 50.0, 2000.0, 50.0);
    private final NumberValue randomHoldDuration = new NumberValue("Random hold duration", this, 100.0, 0.0, 1000.0, 50.0);
    private final NumberValue cooldown = new NumberValue("Cooldown", this, 250.0, 0.0, 2000.0, 50.0);
    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 8.0, 0.1);
    private final BooleanValue disableWhileChasing = new BooleanValue("Disable while chasing", this, false);
    private final BooleanValue ignoreMobs = new BooleanValue("Ignore mobs", this, true);
    private final BooleanValue ignoreTeammates = new BooleanValue("Ignore teammates", this, true);
    private final BooleanValue onlyWhileLeftClicking = new BooleanValue("Only while left clicking", this, false);
    private final BooleanValue onlyWhileRightClicking = new BooleanValue("Only while right clicking", this, false);
    private final BooleanValue onlyWhileTargeting = new BooleanValue("Only while targeting", this, true);

    private int holdTicks;
    private int cooldownTicks;
    private boolean forced;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.release();
            return;
        }
        if (this.cooldownTicks > 0) {
            this.cooldownTicks--;
        }
        boolean sword = this.holdingSword();
        boolean manual = Mouse.isButtonDown(1) && !this.onlyWhileRightClicking.wo();
        boolean block = sword && this.hurtTimeOk() && this.conditions();
        if (this.holdTicks > 0) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            this.holdTicks--;
            if (!block || this.holdTicks == 0) {
                this.holdTicks = 0;
                if (!manual) {
                    this.release();
                }
            }
        } else if (block && !manual && this.cooldownTicks == 0) {
            int duration = (int)Math.ceil(this.maxHoldDuration.wo().doubleValue() / 50.0);
            if (this.randomHoldDuration.wo().doubleValue() > 0.0) {
                int random = (int)Math.ceil(this.randomHoldDuration.wo().doubleValue() / 50.0);
                duration += Math.min(ThreadLocalRandom.current().nextInt(random + 1), ThreadLocalRandom.current().nextInt(random + 1));
            }
            this.holdTicks = duration;
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.forced = true;
        }
    };

    private boolean hurtTimeOk() {
        return aEg.thePlayer.hurtTime <= (int)Math.ceil(this.maxHurtTime.wo().doubleValue() / 50.0);
    }

    private boolean conditions() {
        if (this.onlyWhileLeftClicking.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.onlyWhileRightClicking.wo() && !Mouse.isButtonDown(1)) {
            return false;
        }
        return this.enemyInRange();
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
            if (this.onlyWhileTargeting.wo()) {
                KillAura aura = this.e(KillAura.class);
                if (aura == null || !aura.isEnabled() || aura.jE != ((EntityLivingBase) (entity))) {
                    continue;
                }
            }
            if (this.disableWhileChasing.wo() && this.awayFromPlayer(((EntityLivingBase) (entity)))) {
                continue;
            }
            return aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)));
        }
        return false;
    }

    private boolean awayFromPlayer(EntityLivingBase target) {
        double dx = aEg.thePlayer.posX - target.posX;
        double dz = aEg.thePlayer.posZ - target.posZ;
        if (dx * dx + dz * dz <= 1.0) {
            return false;
        }
        float yawToPlayer = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        return Math.abs(MathHelper.wrapAngleTo180_float(yawToPlayer - target.pl)) > 90.0F;
    }

    private boolean holdingSword() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (event.getPacket() instanceof S12PacketEntityVelocity
                && aEg.thePlayer != null && ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() == aEg.thePlayer.getEntityId()) {
            MainThreadUtil.run(this::release);
        }
    };

    private void release() {
        if (this.forced && aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), false);
            this.cooldownTicks = (int)Math.ceil(this.cooldown.wo().doubleValue() / 50.0);
        }
        this.forced = false;
        this.holdTicks = 0;
    }

    @Override
    public void onDisable() {
        this.release();
    }
}