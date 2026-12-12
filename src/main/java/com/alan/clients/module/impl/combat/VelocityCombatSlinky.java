package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;

/**
 * Velocity Combat，移植自 Slinky：
 * Reduce 延迟缩放正面击退；Jump 受击时跳；Hit 命中后保留 60% motion；Delayed 恢复受击前 motion。
 * 支持概率、移动/武器/鼠标/目标/疾跑条件、保留垂直模式。与已有 Velocity - Slinky 并存。
 */
@ModuleInfo(aliases = {"Velocity Combat - Slinky"}, description = "四模式击退处理（Slinky Combat 变体）", category = Category.COMBAT)
public final class VelocityCombatSlinky extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Reduce")).add(new SubMode("Jump")).add(new SubMode("Hit")).add(new SubMode("Delayed"))
            .setDefault("Reduce");
    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final ModeValue keepVertical = new ModeValue("Keep Vertical", this)
            .add(new SubMode("Never")).add(new SubMode("In Air")).add(new SubMode("Always")).setDefault("In Air");
    private final NumberValue reduceChance = new NumberValue("Reduce Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final NumberValue reduceDelay = new NumberValue("Reduce Delay", this, 0.0, 0.0, 10.0, 1.0);
    private final NumberValue reduceAmount = new NumberValue("Reduce Amount", this, 0.6, 0.0, 1.0, 0.05);
    private final NumberValue fov = new NumberValue("FOV", this, 90.0, 10.0, 180.0, 1.0);
    private final NumberValue jumpChance = new NumberValue("Jump Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue everyHit = new BooleanValue("Every hit", this, false);
    private final BooleanValue requireMoving = new BooleanValue("Require moving", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse", this, false);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, false);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, true);

    private volatile boolean strongKnockback;
    private volatile boolean teleported;
    private double previousX;
    private double previousY;
    private double previousZ;
    private boolean hasPrevious;
    private int delayTicks;
    private boolean attackedThisTick;
    private boolean reducedThisCombo;
    private boolean jumpPressed;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (event.getPacket() instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() == aEg.thePlayer.getEntityId()) {
            this.strongKnockback = true;
        } else if (event.getPacket() instanceof S27PacketExplosion) {
            this.strongKnockback = true;
        } else if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            this.teleported = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        String current = this.mode.wo().getName();
        if (this.teleported) {
            this.teleported = false;
            this.hasPrevious = false;
        }
        if ("Delayed".equals(current) && this.strongKnockback && this.hasPrevious
                && this.conditions() && this.roll(this.chance.wo().doubleValue())) {
            aEg.thePlayer.motionX = this.previousX;
            aEg.thePlayer.motionZ = this.previousZ;
            String vertical = this.keepVertical.wo().getName();
            if ("Always".equals(vertical) || "In Air".equals(vertical) && !aEg.thePlayer.onGround) {
                aEg.thePlayer.motionY = this.previousY;
            }
            this.hasPrevious = false;
        }
        if ("Reduce".equals(current)) {
            this.reduce();
        } else if ("Jump".equals(current)) {
            this.jumpReset();
        }
        this.strongKnockback = false;
        this.attackedThisTick = false;
        this.reducedThisCombo = false;
        this.previousX = aEg.thePlayer.motionX;
        this.previousY = aEg.thePlayer.motionY;
        this.previousZ = aEg.thePlayer.motionZ;
        this.hasPrevious = true;
    };

    private void reduce() {
        if (this.delayTicks <= 0) {
            if (!this.strongKnockback || !this.conditions() || !this.roll(this.reduceChance.wo().doubleValue())) {
                return;
            }
            double speed = Math.sqrt(aEg.thePlayer.motionX * aEg.thePlayer.motionX + aEg.thePlayer.motionZ * aEg.thePlayer.motionZ);
            if (speed == 0.0) {
                return;
            }
            // 参考实现：facing = -yaw*PI/180 - PI，dot = sin(facing)*motionX + cos(facing)*motionZ
            float facing = (float)(-aEg.thePlayer.pl * Math.PI / 180.0 - Math.PI);
            double dot = (Math.sin(facing) * aEg.thePlayer.motionX + Math.cos(facing) * aEg.thePlayer.motionZ) / speed;
            double angle = Math.acos(Math.max(-1.0, Math.min(1.0, dot)));
            if (angle > Math.toRadians(this.fov.wo().doubleValue())) {
                return;
            }
            this.delayTicks = this.reduceDelay.wo().intValue();
            if (this.delayTicks > 0) {
                return;
            }
        } else if (--this.delayTicks > 0) {
            return;
        }
        aEg.thePlayer.motionX *= this.reduceAmount.wo().doubleValue();
        aEg.thePlayer.motionZ *= this.reduceAmount.wo().doubleValue();
    }

    private void jumpReset() {
        if (this.jumpPressed) {
            aEg.thePlayer.movementInput.jump = false;
            this.jumpPressed = false;
            return;
        }
        if (!this.strongKnockback || !this.conditions() || !this.roll(this.jumpChance.wo().doubleValue())
                || !aEg.thePlayer.onGround || !aEg.thePlayer.isSprinting()
                || aEg.thePlayer.motionY > 0.0 || aEg.thePlayer.isPotionActive(Potion.jump)) {
            return;
        }
        aEg.thePlayer.movementInput.jump = true;
        this.jumpPressed = true;
    }

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        this.attackedThisTick = "Hit".equals(this.mode.wo().getName()) && event.getLiving() != null;
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer == null || !this.attackedThisTick || this.reducedThisCombo && !this.everyHit.wo() || !this.conditions()) {
            return;
        }
        aEg.thePlayer.motionX *= 0.6;
        aEg.thePlayer.motionZ *= 0.6;
        this.reducedThisCombo = true;
    };

    private boolean conditions() {
        if (this.requireMoving.wo() && aEg.thePlayer.moveForward <= 0.0F
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        if (this.requireTarget.wo()) {
            boolean found = false;
            for (EntityPlayer player : aEg.theWorld.playerEntities) {
                if (player == aEg.thePlayer || player.getDistanceSqToEntity(aEg.thePlayer) > 36.0) {
                    continue;
                }
                float yaw = (float)Math.toDegrees(Math.atan2(player.posZ - aEg.thePlayer.posZ, player.posX - aEg.thePlayer.posX)) - 90.0F;
                if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= 90.0F) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }

    private boolean roll(double percent) {
        return percent >= 100.0 || ThreadLocalRandom.current().nextDouble(100.0) < percent;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.strongKnockback = false;
        this.teleported = false;
        this.hasPrevious = false;
        this.delayTicks = 0;
        this.jumpPressed = false;
    };

    @Override
    public void onDisable() {
        if (this.jumpPressed && aEg.thePlayer != null) {
            aEg.thePlayer.movementInput.jump = false;
        }
        this.jumpPressed = false;
        this.strongKnockback = false;
        this.hasPrevious = false;
    }
}