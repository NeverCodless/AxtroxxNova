package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;

/**
 * AimAssist，移植自 Slinky C++：
 * Smooth/Fixed/Instant/Silent 四种转向；按距离/血量/hurtTime/FOV 选目标，支持 sticky、
 * 死亡区、水平/垂直速度、hitbox 修正、平滑噪声、预测、视线/武器/鼠标/疾跑过滤。
 * 源的逐帧 dt/随机 walk 简化为每 tick 固定步进。
 */
@ModuleInfo(aliases = {"AimAssist - Slinky"}, description = "多模式平滑瞄准（移植自 Slinky）", category = Category.COMBAT)
public final class AimAssistSlinky extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Smooth")).add(new SubMode("Fixed")).add(new SubMode("Instant")).add(new SubMode("Silent"))
            .setDefault("Smooth");
    private final ModeValue sortBy = new ModeValue("Sort by", this)
            .add(new SubMode("Distance")).add(new SubMode("Health")).add(new SubMode("Hurt Time")).add(new SubMode("FOV"))
            .setDefault("Distance");
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 1.0, 360.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 6.0, 1.0, 20.0, 0.1);
    private final NumberValue horizontalSpeed = new NumberValue("Horizontal Speed", this, 10.0, 1.0, 30.0, 0.5);
    private final NumberValue verticalSpeed = new NumberValue("Vertical Speed", this, 10.0, 1.0, 30.0, 0.5);
    private final NumberValue deadzone = new NumberValue("Deadzone", this, 1.0, 0.0, 10.0, 0.1);
    private final NumberValue nearDistance = new NumberValue("Near Distance", this, 0.0, 0.0, 5.0, 0.1);
    private final NumberValue predict = new NumberValue("Predict", this, 0.0, 0.0, 1.0, 0.05);
    private final NumberValue hitboxHorizontal = new NumberValue("Hitbox Horizontal", this, 0.2, 0.0, 1.0, 0.05);
    private final NumberValue hitboxVertical = new NumberValue("Hitbox Vertical", this, 0.2, 0.0, 1.0, 0.05);
    private final NumberValue randomization = new NumberValue("Aim Randomisation", this, 0.1, 0.0, 1.0, 0.05);
    private final BooleanValue lockVertical = new BooleanValue("Lock on vertical", this, false);
    private final BooleanValue sticky = new BooleanValue("Sticky target", this, true);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, false);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse pressed", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue ignoreInvisible = new BooleanValue("Ignore invisible", this, true);
    private final BooleanValue requireLineSight = new BooleanValue("Require line of sight", this, true);
    private final BooleanValue disableOnBlockBreak = new BooleanValue("Disable on block break", this, true);

    private EntityPlayer target;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null || !this.conditions()) {
            this.target = null;
            return;
        }
        if (this.sticky.wo() && this.target != null && this.targetDistance(this.target) >= 0.0) {
            this.aim(this.target);
            return;
        }
        this.target = this.selectTarget();
        if (this.target != null) {
            this.aim(this.target);
        }
    };

    private boolean conditions() {
        if (this.requireSprint.wo() && !aEg.thePlayer.isSprinting()
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        return !this.disableOnBlockBreak.wo() || !aEg.gameSettings.cgK.isKeyDown()
                || aEg.objectMouseOver == null || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK;
    }

    private EntityPlayer selectTarget() {
        EntityPlayer best = null;
        double bestScore = Double.MAX_VALUE;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            double distance = this.targetDistance(player);
            if (distance < 0.0) {
                continue;
            }
                        double axtroxx$switch0;
            switch ((this.sortBy.wo().getName())) {
                case "Health":
                    axtroxx$switch0 = player.getHealth();
                    break;
                case "Hurt Time":
                    axtroxx$switch0 = player.hurtTime;
                    break;
                case "FOV":
                    axtroxx$switch0 = Math.abs(MathHelper.wrapAngleTo180_float(this.yawTo(player) - aEg.thePlayer.pl));
                    break;
                default:
                    axtroxx$switch0 = distance;
                    break;
            }
double score = axtroxx$switch0;
            if (score < bestScore) {
                bestScore = score;
                best = player;
            }
        }
        return best;
    }

    private double targetDistance(EntityPlayer player) {
        if (player == aEg.thePlayer || player.isDead || this.ignoreInvisible.wo() && player.isInvisible()
                || FriendManager.isFriend(player.getName()) || TeamsExhibition.isSameTeam(player)
                || Client.a.getBotManager().a(player)
                || Math.abs(MathHelper.wrapAngleTo180_float(this.yawTo(player) - aEg.thePlayer.pl)) > this.fov.wo().floatValue()
                || this.requireLineSight.wo() && !aEg.thePlayer.canEntityBeSeen(player)) {
            return -1.0;
        }
        double distance = this.distanceToBox(player);
        return distance > this.range.wo().doubleValue() || distance < this.nearDistance.wo().doubleValue() ? -1.0 : distance;
    }

    private void aim(EntityPlayer player) {
        double px = player.posX + (player.posX - player.lastTickPosX) * this.predict.wo().doubleValue() * 4.0;
        double py = player.posY + (player.posY - player.lastTickPosY) * this.predict.wo().doubleValue() * 4.0;
        double pz = player.posZ + (player.posZ - player.lastTickPosZ) * this.predict.wo().doubleValue() * 4.0;
        AxisAlignedBB box = player.getEntityBoundingBox().expand(0.1, 0.1, 0.1);
        double nearestX = MathHelper.clamp_double(aEg.thePlayer.posX, box.minX, box.maxX);
        double nearestY = MathHelper.clamp_double(aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), box.minY, box.maxY);
        double nearestZ = MathHelper.clamp_double(aEg.thePlayer.posZ, box.minZ, box.maxZ);
        double distance = this.distanceToBox(player);
        double correction = this.hitboxHorizontal.wo().doubleValue() * (distance < 3.5 ? distance / 3.5 : 1.0);
        double headY = py + player.getEyeHeight();
        double aimX = px + (nearestX - px) * correction;
        double aimZ = pz + (nearestZ - pz) * correction;
        double aimY = headY + (nearestY - headY) * this.hitboxVertical.wo().doubleValue();
        double noise = this.randomization.wo().doubleValue() * (distance < 3.5 ? distance / 3.5 * 0.9 + 0.1 : 1.0);
        aimX += Math.sin(aEg.thePlayer.ticksExisted * 0.37 + player.getEntityId()) * noise * 0.5;
        aimY += Math.sin(aEg.thePlayer.ticksExisted * 0.29 + player.getEntityId() + 1000.0) * noise * 0.5;
        aimZ += Math.sin(aEg.thePlayer.ticksExisted * 0.31 + player.getEntityId() + 2000.0) * noise * 0.25;
        double dx = aimX - aEg.thePlayer.posX;
        double dy = aimY - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = aimZ - aEg.thePlayer.posZ;
        float wantedYaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float wantedPitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float yawDiff = MathHelper.wrapAngleTo180_float(wantedYaw - aEg.thePlayer.pl);
        float pitchDiff = wantedPitch - aEg.thePlayer.rotationPitch;
        float dead = this.deadzone.wo().floatValue();
        if (Math.abs(yawDiff) <= dead) {
            yawDiff = 0.0F;
        } else {
            yawDiff -= Math.copySign(dead, yawDiff);
        }
        if (Math.abs(pitchDiff) <= dead) {
            pitchDiff = 0.0F;
        } else {
            pitchDiff -= Math.copySign(dead, pitchDiff);
        }
        String current = this.mode.wo().getName();
        float yawStep;
        float pitchStep;
        if ("Instant".equals(current)) {
            yawStep = yawDiff;
            pitchStep = this.lockVertical.wo() ? pitchDiff : 0.0F;
        } else {
            double speedH = this.horizontalSpeed.wo().doubleValue();
            double speedV = this.verticalSpeed.wo().doubleValue();
            if ("Fixed".equals(current)) {
                yawStep = MathHelper.clamp_float(yawDiff, (float)-(speedH * speedH * 0.25), (float)(speedH * speedH * 0.25));
                pitchStep = MathHelper.clamp_float(pitchDiff, (float)-(speedV * speedV * 0.25), (float)(speedV * speedV * 0.25));
            } else {
                yawStep = yawDiff * (float)Math.min(1.0, speedH * speedH * 0.025);
                pitchStep = pitchDiff * (float)Math.min(1.0, speedV * speedV * 0.025);
            }
            float pitchFactor = Math.max(0.0F, 1.0F - Math.abs(yawDiff) / 80.0F);
            pitchStep *= pitchFactor;
        }
        float yaw = aEg.thePlayer.pl + yawStep;
        float pitch = MathHelper.clamp_float(aEg.thePlayer.rotationPitch + pitchStep, -90.0F, 90.0F);
        if ("Silent".equals(current)) {
            RotationComponent.setRotations(new Vector2f(yaw, pitch), 180.0F, MovementFix.NORMAL);
        } else {
            aEg.thePlayer.pl = yaw;
            aEg.thePlayer.rotationPitch = pitch;
        }
    }

    private float yawTo(EntityPlayer player) {
        return (float)Math.toDegrees(Math.atan2(player.posZ - aEg.thePlayer.posZ, player.posX - aEg.thePlayer.posX)) - 90.0F;
    }

    private double distanceToBox(EntityPlayer player) {
        AxisAlignedBB box = player.getEntityBoundingBox();
        double dx = Math.max(Math.max(box.minX - aEg.thePlayer.posX, aEg.thePlayer.posX - box.maxX), 0.0);
        double dy = Math.max(Math.max(box.minY - aEg.thePlayer.posY, aEg.thePlayer.posY - box.maxY), 0.0);
        double dz = Math.max(Math.max(box.minZ - aEg.thePlayer.posZ, aEg.thePlayer.posZ - box.maxZ), 0.0);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}