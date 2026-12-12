package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;

/**
 * MoreKB，移植自 Augustus：
 * 目标 hurtTime==10 后按 Reset time 触发一次疾跑重置，可选 LegitSneak/Legit/Fast/STap/
 * LessPacket/Packet/DoublePacket/One；支持 Double reset、Fail reset、仅疾跑/仅击退附魔/非点击时。
 * 源的多选权重模式简化为单一 Mode；LegitSneak 的隐藏眼高动画未复刻。
 */
@ModuleInfo(aliases = {"MoreKB - Augustus"}, description = "延迟疾跑重置（移植自 Augustus）", category = Category.COMBAT)
public final class MoreKBAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("STap")).add(new SubMode("LegitSneak")).add(new SubMode("Legit"))
            .add(new SubMode("LegitFast")).add(new SubMode("Fast")).add(new SubMode("LessPacket"))
            .add(new SubMode("Packet")).add(new SubMode("DoublePacket")).add(new SubMode("One"))
            .setDefault("Legit");
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 20.0, 180.0, 1.0);
    private final BooleanValue ignoreEatingTargets = new BooleanValue("Ignore eating targets", this, false);
    private final BooleanValue onlyAtSprinting = new BooleanValue("Only at sprinting", this, true);
    private final BooleanValue dontResetIfLegit = new BooleanValue("Don't reset if already legit", this, false);
    private final BooleanValue waitForDamage = new BooleanValue("Wait for damage", this, false);
    private final NumberValue resetTime = new NumberValue("Sprint Reset Time", this, 4.0, 0.0, 10.0, 1.0);
    private final NumberValue resetTicks = new NumberValue("Sprint Reset Ticks", this, 1.0, 1.0, 5.0, 1.0);
    private final BooleanValue doubleReset = new BooleanValue("Double Sprint Reset", this, true);
    private final NumberValue doubleTiming = new NumberValue("Double Reset Timing", this, 12.0, 0.0, 20.0, 1.0);
    private final NumberValue doubleDelay = new NumberValue("Double Reset Delay", this, 12.0, 0.0, 30.0, 1.0);
    private final BooleanValue failReset = new BooleanValue("Fail Sprint Reset", this, true);
    private final NumberValue failDelay = new NumberValue("Fail Delay", this, 16.0, 0.0, 150.0, 1.0);
    private final NumberValue failDuration = new NumberValue("Fail Duration", this, 2.0, 1.0, 10.0, 1.0);
    private final BooleanValue onlyWhileKBItem = new BooleanValue("Only while KB item", this, false);
    private final BooleanValue onlyWhenNotClicking = new BooleanValue("Only when not clicking", this, true);

    private EntityLivingBase target;
    private boolean pendingReset;
    private int remainingResetTicks;
    private int ticksSinceHit;
    private int hitsSinceFail;
    private int remainingFailHits;
    private boolean doublePerformed;
    private volatile boolean legitReset;
    private boolean forcedSneak;
    private long lastHurt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        EntityLivingBase current = this.findTarget();
        if (current != null) {
            this.target = current;
        }
        if (this.target != null && this.target.hurtTime == 10) {
            this.legitReset = false;
        }
        if (aEg.thePlayer.isSneaking() || aEg.thePlayer.movementInput.moveForward != 1.0F || aEg.thePlayer.isBlocking()) {
            this.legitReset = true;
        }
        if (this.legitReset && this.dontResetIfLegit.wo()) {
            this.pendingReset = false;
            this.remainingResetTicks = 0;
        }
        if (aEg.thePlayer.hurtTime == 10) {
            this.lastHurt = System.currentTimeMillis();
        }
        if (this.target != null && this.target.hurtTime == 10 && this.targetAllowed()) {
            this.pendingReset = !this.shouldFail();
            this.ticksSinceHit = 0;
            this.target = null;
            this.hitsSinceFail++;
            this.doublePerformed = false;
        }
        if (this.pendingReset && this.canReset() && this.ticksSinceHit == this.resetTime.wo().intValue()) {
            this.remainingResetTicks = this.resetTicks.wo().intValue();
            this.pendingReset = false;
        }
        if (this.remainingResetTicks > 0) {
            this.remainingResetTicks--;
            this.executeReset(false);
        }
        if (this.doubleReset.wo() && this.remainingResetTicks == 0 && this.canReset()
                && this.ticksSinceHit == this.doubleTiming.wo().intValue()
                && this.hitsSinceFail >= this.doubleDelay.wo().intValue() && !this.doublePerformed) {
            this.executeReset(true);
            this.doublePerformed = true;
            this.hitsSinceFail = 0;
        }
        this.ticksSinceHit++;
    };

    private boolean canReset() {
        if (this.waitForDamage.wo() && System.currentTimeMillis() - this.lastHurt < 500L) {
            return false;
        }
        if (this.onlyAtSprinting.wo()) {
            // 开启时按客户端 isSprinting 判定（点击瞬间也算冲刺）；关闭时按服务端同步的冲刺 tick 判定
            return this.onlyWhenNotClicking.wo() ? aEg.thePlayer.isSprinting() : aEg.thePlayer.cqL > 0;
        }
        return true;
    }

    private boolean shouldFail() {
        this.remainingFailHits--;
        if (this.failReset.wo() && this.hitsSinceFail >= this.failDelay.wo().intValue()) {
            this.remainingFailHits = this.failDuration.wo().intValue();
            this.hitsSinceFail = 0;
        }
        return this.remainingFailHits > 0;
    }

    private boolean targetAllowed() {
        return (!this.ignoreEatingTargets.wo()
                || !(this.target instanceof net.minecraft.entity.player.EntityPlayer)
                || !((net.minecraft.entity.player.EntityPlayer) this.target).isUsingItem())
                && (!this.onlyWhileKBItem.wo() || EnchantmentHelper.getKnockbackModifier(aEg.thePlayer) > 0)
                && this.inFov();
    }

    private boolean inFov() {
        double dx = this.target.posX - aEg.thePlayer.posX;
        double dz = this.target.posZ - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        return Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.fov.wo().floatValue();
    }

    private EntityLivingBase findTarget() {
        if (aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit instanceof EntityLivingBase) {
            return (EntityLivingBase) aEg.objectMouseOver.entityHit;
        }
        KillAura aura = this.e(KillAura.class);
        return aura != null && aura.isEnabled() ? aura.jE : null;
    }

    private void executeReset(boolean doubleReset) {
        String current = this.mode.wo().getName();
        if ("LegitSneak".equals(current)) {
            aEg.thePlayer.movementInput.sneak = true;
            this.forcedSneak = true;
        } else if ("Legit".equals(current)) {
            aEg.thePlayer.movementInput.moveForward = 0.0F;
        } else if ("LegitFast".equals(current) || "Fast".equals(current) || "One".equals(current)) {
            aEg.thePlayer.setSprinting(false);
        } else if ("LessPacket".equals(current)) {
            if (aEg.thePlayer.isSprinting()) {
                aEg.thePlayer.setSprinting(false);
            }
            send(C0BPacketEntityAction.Action.START_SPRINTING);
            aEg.thePlayer.setSprinting(true);
        } else if ("Packet".equals(current)) {
            send(C0BPacketEntityAction.Action.STOP_SPRINTING);
            send(C0BPacketEntityAction.Action.START_SPRINTING);
            aEg.thePlayer.setSprinting(true);
        } else if ("DoublePacket".equals(current)) {
            send(C0BPacketEntityAction.Action.STOP_SPRINTING);
            send(C0BPacketEntityAction.Action.START_SPRINTING);
            send(C0BPacketEntityAction.Action.STOP_SPRINTING);
            send(C0BPacketEntityAction.Action.START_SPRINTING);
            aEg.thePlayer.setSprinting(true);
        } else if (doubleReset) {
            aEg.thePlayer.setSprinting(false);
        }
    }

    private void send(C0BPacketEntityAction.Action action) {
        PacketUtil.sendNoEvent(new C0BPacketEntityAction(aEg.thePlayer, action));
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (event.dq() instanceof C0BPacketEntityAction
                && ((C0BPacketEntityAction) event.dq()).getAction() == C0BPacketEntityAction.Action.START_SPRINTING) {
            this.legitReset = false;
        }
    };

    @Override
    public void onDisable() {
        if (this.forcedSneak && aEg.thePlayer != null) {
            aEg.thePlayer.movementInput.sneak = false;
        }
        this.forcedSneak = false;
        this.target = null;
        this.pendingReset = false;
        this.remainingResetTicks = 0;
    }
}