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
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.MathHelper;

/**
 * KnockbackDisplace Combat，移植自 Slinky：
 * 攻击时取消本刀，先偏转 yaw/pitch 一 tick；下一 tick 还原视角并重新攻击。
 * Hide rotation 暂存偏转期间的 C03；支持 Left/Right/Random/Strafe/AgainstStrafe 与击退附魔/疾跑条件。
 * 与已有 KnockbackDisplaceSlinky、RavenB4 Displace 并存。
 */
@ModuleInfo(aliases = {"KnockbackDisplace Combat - Slinky"}, description = "偏转后补刀（Slinky Combat 变体）", category = Category.COMBAT)
public final class KnockbackDisplaceCombatSlinky extends Module {

    private final NumberValue cooldownValue = new NumberValue("Cooldown", this, 9.0, 0.0, 20.0, 1.0);
    private final NumberValue angle = new NumberValue("Angle", this, 45.0, 5.0, 180.0, 1.0);
    private final ModeValue directionMode = new ModeValue("Direction", this)
            .add(new SubMode("Left")).add(new SubMode("Right")).add(new SubMode("Random"))
            .add(new SubMode("Strafe")).add(new SubMode("Against Strafe")).setDefault("Random");
    private final BooleanValue hideRotation = new BooleanValue("Hide rotation", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireKBEnchant = new BooleanValue("Require KB enchant", this, false);
    private final BooleanValue requireFacingAway = new BooleanValue("Require facing away", this, false);

    private final ConcurrentLinkedQueue<Packet<?>> queue = new ConcurrentLinkedQueue<>();
    private EntityLivingBase pendingTarget;
    private float savedYaw;
    private float savedPitch;
    private boolean displacing;
    private int hideTicks;
    private int cooldown;
    private int ticksSinceReset = 99;
    private int lastStrafeSign;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.displacing) {
            event.setCancelled();
            return;
        }
        EntityLivingBase target = event.getLiving();
        if (!(target instanceof EntityPlayer) || FriendManager.isFriend(((EntityPlayer) (target)).getName())
                || TeamsExhibition.isSameTeam(((EntityPlayer) (target))) || Client.a.getBotManager().a(((EntityPlayer) (target)))
                || this.ticksSinceReset < 9 || this.cooldown > 0 || !this.allowed()
                || this.requireFacingAway.wo() && !this.facingAway(((EntityPlayer) (target)))) {
            return;
        }
        this.savedYaw = aEg.thePlayer.pl;
        this.savedPitch = aEg.thePlayer.rotationPitch;
        int direction = this.direction();
        if (direction == 0) {
            return;
        }
        float yawOffset = (this.angle.wo().floatValue() - ThreadLocalRandom.current().nextFloat() * 10.0F) * direction;
        float pitchOffset = ThreadLocalRandom.current().nextFloat() * 10.0F + 10.0F;
        if (ThreadLocalRandom.current().nextBoolean()) {
            pitchOffset = -pitchOffset;
        }
        aEg.thePlayer.pl = MathHelper.wrapAngleTo180_float(this.savedYaw + yawOffset);
        aEg.thePlayer.rotationPitch = MathHelper.clamp_float(this.savedPitch + pitchOffset, -90.0F, 90.0F);
        this.pendingTarget = target;
        this.displacing = true;
        this.hideTicks = this.hideRotation.wo() ? 2 : 0;
        this.cooldown = this.cooldownValue.wo().intValue();
        event.setCancelled();
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.ticksSinceReset++;
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        float strafe = aEg.thePlayer.movementInput.moveStrafe;
        int sign = strafe > 0.0F ? 1 : strafe < 0.0F ? -1 : 0;
        if (sign != 0) {
            this.lastStrafeSign = sign;
        }
        if (this.displacing) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
            this.flush();
            this.hideTicks = 0;
            EntityLivingBase target = this.pendingTarget;
            this.pendingTarget = null;
            this.displacing = false;
            if (target != null && !target.isDead) {
                aEg.playerController.attackEntity(aEg.thePlayer, target);
                aEg.thePlayer.swingItem();
            }
        }
    };

    private boolean facingAway(EntityPlayer player) {
        float yawToPlayer = (float)Math.toDegrees(Math.atan2(aEg.thePlayer.posZ - player.posZ,
                aEg.thePlayer.posX - player.posX)) - 90.0F;
        return Math.abs(MathHelper.wrapAngleTo180_float(yawToPlayer - player.pl)) > 90.0F;
    }

    private boolean allowed() {
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        int knockback = EnchantmentHelper.getKnockbackModifier(aEg.thePlayer);
        if (this.requireKBEnchant.wo() && knockback <= 0 || !this.requireKBEnchant.wo() && knockback <= 0 && !aEg.thePlayer.isSprinting()) {
            return false;
        }
        return true;
    }

    private int direction() {
                int axtroxx$switch0;
        switch ((this.directionMode.wo().getName())) {
            case "Left":
                axtroxx$switch0 = -1;
                break;
            case "Right":
                axtroxx$switch0 = 1;
                break;
            case "Random":
                axtroxx$switch0 = ThreadLocalRandom.current().nextBoolean() ? -1 : 1;
                break;
            case "Strafe":
                axtroxx$switch0 = this.lastStrafeSign;
                break;
            default:
                axtroxx$switch0 = -this.lastStrafeSign;
                break;
        }
return axtroxx$switch0;
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.hideTicks > 0 && event.dq() instanceof C03PacketPlayer) {
            event.setCancelled();
            this.queue.add(((C03PacketPlayer) (event.dq())));
        }
    };

    private void flush() {
        Packet<?> packet;
        while ((packet = this.queue.poll()) != null) {
            PacketUtil.sendNoEvent(packet);
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
    }

    private void reset() {
        if (this.displacing && aEg.thePlayer != null) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
        }
        this.displacing = false;
        this.pendingTarget = null;
        this.hideTicks = 0;
        this.cooldown = 0;
        this.flush();
    }
}