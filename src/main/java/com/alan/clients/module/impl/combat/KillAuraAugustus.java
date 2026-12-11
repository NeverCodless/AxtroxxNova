package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.KillAuraBase;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

@ModuleInfo(aliases={"KillAura - Augustus"}, description="Augustus \u98ce\u683c KillAura\uff08AimSpeed/\u53cd\u5e94\u65f6\u95f4/\u968f\u673a\u5316\uff09", category=Category.COMBAT)
public final class KillAuraAugustus
extends KillAuraBase {
    private final ModeValue rangeMode = new ModeValue("RangeMode", this).add(new Mode[]{new SubMode("Simple")}).add(new Mode[]{new SubMode("Dual")}).setDefault("Simple");
    private final NumberValue range = new NumberValue("Range", this, 3.0, 3.0, 6.0, 0.1);
    private final NumberValue preAimRange = new NumberValue("PreAimRange", this, 6.0, 0.0, 15.0, 0.1);
    private final NumberValue aimSpeed = new NumberValue("AimSpeed", this, 75.0, 0.0, 100.0, 1.0);
    private final NumberValue decelerationPre = new NumberValue("Decelerationfactor Pre", this, 12.5, 0.0, 100.0, 0.1);
    private final NumberValue decelerationPost = new NumberValue("Decelerationfactor Post", this, 0.0, 0.0, 100.0, 0.1);
    private final NumberValue reactionTime = new NumberValue("Reaction Time", this, 2.0, 0.0, 6.0, 0.1);
    private final NumberValue attention = new NumberValue("Attention", this, 3.0, 0.0, 10.0, 0.1);
    private final NumberValue additionalInaccuracy = new NumberValue("Additional inaccuracy", this, 0.0, 0.0, 100.0, 1.0);
    private final NumberValue maxAimpointAngle = new NumberValue("Max Aimpoint Anglediff", this, 60.0, 0.0, 180.0, 1.0);
    private final NumberValue yawOffset = new NumberValue("Rotation Yaw Offset", this, 0.0, -180.0, 180.0, 1.0);
    private final NumberValue pitchOffset = new NumberValue("Rotation Pitch Offset", this, 0.0, -90.0, 90.0, 1.0);
    private final BooleanValue aimThroughWalls = new BooleanValue("AimThroughWalls", (Module)this, (Boolean)false);
    private final ModeValue rotationMode = new ModeValue("RotationMode", this).add(new Mode[]{new SubMode("Head")}).add(new Mode[]{new SubMode("BestHitVec")}).add(new Mode[]{new SubMode("NearestHitVec")}).setDefault("BestHitVec");
    private final ModeValue fixRotation = new ModeValue("FixRotationMode", this).add(new Mode[]{new SubMode("None")}).add(new Mode[]{new SubMode("OnlyWhenNeed")}).add(new Mode[]{new SubMode("Always")}).setDefault("None");
    private final ModeValue randomize = new ModeValue("Randomize", this).add(new Mode[]{new SubMode("None")}).add(new Mode[]{new SubMode("Basic")}).add(new Mode[]{new SubMode("Doubled")}).add(new Mode[]{new SubMode("OnlyRotation")}).add(new Mode[]{new SubMode("Hybrid")}).add(new Mode[]{new SubMode("PolarTest")}).add(new Mode[]{new SubMode("Circle")}).add(new Mode[]{new SubMode("Advanced")}).add(new Mode[]{new SubMode("Noise")}).add(new Mode[]{new SubMode("Turbo")}).add(new Mode[]{new SubMode("Noise2")}).add(new Mode[]{new SubMode("Noise3")}).add(new Mode[]{new SubMode("LegitTest")}).setDefault("OnlyRotation");
    private final NumberValue randomStrength = new NumberValue("RandomStrength", this, 1.25, 0.01, 5.0, 0.01);
    private final ModeValue clickMode = new ModeValue("ClickMode", this).add(new Mode[]{new SubMode("Basic")}).add(new Mode[]{new SubMode("Deviation")}).add(new Mode[]{new SubMode("Simple")}).add(new Mode[]{new SubMode("Advanced")}).add(new Mode[]{new SubMode("Recorded")}).add(new Mode[]{new SubMode("Smart")}).setDefault("Advanced");
    private final NumberValue cps = new NumberValue("SimpleCPS", this, 12.0, 1.0, 20.0, 0.5);
    private final ModeValue attackMode = new ModeValue("AttackMode", this).add(new Mode[]{new SubMode("Legit")}).add(new Mode[]{new SubMode("Packet")}).add(new Mode[]{new SubMode("Multi")}).setDefault("Legit");
    private final NumberValue maxTargets = new NumberValue("MaxTargets", this, 10.0, 1.0, 20.0, 1.0);
    private final ModeValue blockMode = new ModeValue("BlockMode", this).add(new Mode[]{new SubMode("None")}).add(new Mode[]{new SubMode("Constant")}).add(new Mode[]{new SubMode("Pre")}).add(new Mode[]{new SubMode("Post")}).add(new Mode[]{new SubMode("UnblockOnHit")}).setDefault("None");
    private final ModeValue targetSort = new ModeValue("TargetSort", this).add(new Mode[]{new SubMode("Single")}).add(new Mode[]{new SubMode("FOV")}).add(new Mode[]{new SubMode("Health")}).add(new Mode[]{new SubMode("Distance")}).add(new Mode[]{new SubMode("Short")}).add(new Mode[]{new SubMode("ShortSwitch")}).add(new Mode[]{new SubMode("UltimateSwitch")}).setDefault("UltimateSwitch");
    private final NumberValue targetDelay = new NumberValue("TargetDelay", this, 0.0, 0.0, 1000.0, 1.0);
    private final BooleanValue players = new BooleanValue("Players", (Module)this, (Boolean)true);
    private final BooleanValue mobs = new BooleanValue("Mobs", (Module)this, (Boolean)true);
    private final BooleanValue animals = new BooleanValue("Animals", (Module)this, (Boolean)false);
    private final BooleanValue invisibles = new BooleanValue("Invisibles", (Module)this, (Boolean)false);
    private final BooleanValue teammates = new BooleanValue("Teammates", (Module)this, (Boolean)false);
    private long firstSeenAt;
    private long lastTargetSwitchAt;
    private int switchIndex;
    private float noisePhase;
    private double lastYawStep;
    private double lastPitchStep;
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        boolean blocking;
        if (!this.worldReady()) {
            return;
        }
        double attackRange = (this.range.wo()).doubleValue();
        double preRange = "Dual".equals(((Mode)this.rangeMode.wo()).getName()) ? (this.preAimRange.wo()).doubleValue() : attackRange;
        this.refreshTargets(preRange, (Boolean)this.players.wo(), (Boolean)this.invisibles.wo(), (Boolean)this.animals.wo(), (Boolean)this.mobs.wo(), (Boolean)this.teammates.wo(), 360.0, (Boolean)this.aimThroughWalls.wo());
        if (this.candidates.isEmpty()) {
            this.target = null;
            this.firstSeenAt = 0L;
            return;
        }
        this.sortTargets(this.candidates, this.sortKey());
        long now = System.currentTimeMillis();
        if (this.target == null || !this.candidates.contains(this.target) || now - this.lastTargetSwitchAt >= Math.max(50L, (this.targetDelay.wo()).longValue())) {
            int limit = Math.min(Math.max(1, (this.maxTargets.wo()).intValue()), this.candidates.size());
            this.switchIndex = (this.switchIndex + 1) % limit;
            this.target = (EntityLivingBase)this.candidates.get(this.switchIndex);
            this.lastTargetSwitchAt = now;
            this.firstSeenAt = now;
        }
        if (this.target == null) {
            return;
        }
        if (this.firstSeenAt == 0L) {
            this.firstSeenAt = now;
        }
        if (now - this.firstSeenAt < (long)((this.reactionTime.wo()).doubleValue() * 50.0)) {
            return;
        }
        this.applyRotation(this.target);
        if (PlayerUtil.v((Entity)this.target) > attackRange) {
            return;
        }
        if (!this.reachableNow(this.target, attackRange, (Boolean)this.aimThroughWalls.wo())) {
            return;
        }
        if (!this.canAttackNow(this.attackCps(), this.attackCps())) {
            return;
        }
        boolean bl = blocking = !"None".equals(((Mode)this.blockMode.wo()).getName());
        if (blocking) {
            this.stopBlock();
        }
        if ("Packet".equals(((Mode)this.attackMode.wo()).getName())) {
            this.doAttack(this.target, true, false);
        } else {
            KillAuraAugustus.aEg.playerController.attackEntity((EntityPlayer)KillAuraAugustus.aEg.thePlayer, (Entity)this.target);
            KillAuraAugustus.aEg.thePlayer.swingItem();
            ++this.attackCount;
        }
        if (blocking) {
            this.startBlock();
        }
    };

    private double stepLimit() {
        return (this.aimSpeed.wo()).doubleValue() / 100.0 * 8.0 + 2.0;
    }

    private void applyRotation(EntityLivingBase entity) {
        boolean snap;
        Vector2f desired = this.rotationTo(entity);
        float yaw = desired.getX() + (this.yawOffset.wo()).floatValue();
        float pitch = desired.getY() + (this.pitchOffset.wo()).floatValue();
        float currentYaw = KillAuraAugustus.aEg.thePlayer.pl;
        float currentPitch = KillAuraAugustus.aEg.thePlayer.rotationPitch;
        float deltaYaw = MathHelper.wrapAngleTo180_float((float)(yaw - currentYaw));
        float deltaPitch = pitch - currentPitch;
        float absYaw = Math.abs(deltaYaw);
        boolean bl = snap = "Always".equals(((Mode)this.fixRotation.wo()).getName()) || "OnlyWhenNeed".equals(((Mode)this.fixRotation.wo()).getName()) && absYaw > 25.0f;
        if (snap) {
            RotationComponent.setRotations(new Vector2f(yaw, pitch), 10.0, MovementFix.NORMAL);
            return;
        }
        if ((double)Math.abs(deltaYaw) > (this.maxAimpointAngle.wo()).doubleValue() && (double)Math.abs(deltaPitch) > (this.maxAimpointAngle.wo()).doubleValue()) {
            return;
        }
        double limit = this.stepLimit();
        double preFactor = 1.0 - (this.decelerationPre.wo()).doubleValue() / 100.0;
        double factor = this.attackCount == 0 ? preFactor : 1.0 - (this.decelerationPost.wo()).doubleValue() / 100.0;
        double yawStep = KillAuraAugustus.clamp((double)deltaYaw * Math.max(0.05, factor), limit);
        double pitchStep = KillAuraAugustus.clamp((double)deltaPitch * Math.max(0.05, factor), limit);
        double[] noise = this.randomNoise();
        yawStep += noise[0];
        pitchStep += noise[1];
        double attentionBoost = 1.0 + Math.min(1.0, (this.attention.wo()).doubleValue() / 10.0);
        this.lastYawStep = yawStep *= attentionBoost;
        this.lastPitchStep = pitchStep *= attentionBoost;
        RotationComponent.setRotations(new Vector2f(currentYaw + (float)yawStep, currentPitch + (float)pitchStep), 10.0, MovementFix.NORMAL);
    }

    private Vector2f rotationTo(EntityLivingBase entity) {
        double ty;
        double tx;
        double ex = KillAuraAugustus.aEg.thePlayer.posX;
        double ey = KillAuraAugustus.aEg.thePlayer.posY + (double)KillAuraAugustus.aEg.thePlayer.getEyeHeight();
        double ez = KillAuraAugustus.aEg.thePlayer.posZ;
                double axtroxx$switch0;
        switch ((((Mode)this.rotationMode.wo()).getName())) {
            case "Head":
            {
                tx = entity.posX;
                ty = entity.posY + (double)entity.getEyeHeight() * 0.9;
                axtroxx$switch0 = entity.posZ;
                            break;
            }
            case "NearestHitVec":
            {
                tx = Math.max(entity.getEntityBoundingBox().minX, Math.min(ex, entity.getEntityBoundingBox().maxX));
                ty = Math.max(entity.getEntityBoundingBox().minY, Math.min(ey, entity.getEntityBoundingBox().maxY));
                axtroxx$switch0 = Math.max(entity.getEntityBoundingBox().minZ, Math.min(ez, entity.getEntityBoundingBox().maxZ));
                            break;
            }
            default:
            {
                tx = (entity.getEntityBoundingBox().minX + entity.getEntityBoundingBox().maxX) / 2.0;
                ty = (entity.getEntityBoundingBox().minY + entity.getEntityBoundingBox().maxY) / 2.0;
                axtroxx$switch0 = (entity.getEntityBoundingBox().minZ + entity.getEntityBoundingBox().maxZ) / 2.0;
                            break;
            }
        }
double tz = axtroxx$switch0;
        double dx = tx - ex;
        double dy = ty - ey;
        double dz = tz - ez;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
        return new Vector2f(yaw, pitch);
    }

    private double[] randomNoise() {
        String mode = ((Mode)this.randomize.wo()).getName();
        if ("None".equals(mode)) {
            return new double[]{0.0, 0.0};
        }
        double strength = (this.randomStrength.wo()).doubleValue();
        double inaccuracy = (this.additionalInaccuracy.wo()).doubleValue() / 100.0 * 20.0;
        this.noisePhase += 0.35f;
        if ("Noise3".equals(mode) || "Noise2".equals(mode)) {
            double s = Math.sin(this.noisePhase) * strength * 0.6;
            double c = Math.cos((double)this.noisePhase * 0.7) * strength * 0.4;
            return new double[]{s + inaccuracy, c + inaccuracy * 0.5};
        }
        double yaw = ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * strength * 0.5 + inaccuracy;
        double pitch = ThreadLocalRandom.current().nextDouble(-1.0, 1.0) * strength * 0.3 + inaccuracy * 0.5;
        return new double[]{yaw, pitch};
    }

    private double attackCps() {
        double base = (this.cps.wo()).doubleValue();
        if ("Advanced".equals(((Mode)this.clickMode.wo()).getName()) || "Recorded".equals(((Mode)this.clickMode.wo()).getName()) || "Smart".equals(((Mode)this.clickMode.wo()).getName())) {
            return Math.max(1.0, base + ThreadLocalRandom.current().nextDouble(-1.5, 1.5));
        }
        return base;
    }

    private String sortKey() {
        switch (((Mode)this.targetSort.wo()).getName()) {
            case "FOV": {
                return "FoV";
            }
            case "Health": {
                return "Health";
            }
        }
        return "Distance";
    }

    private static double clamp(double value, double limit) {
        return Math.max(-limit, Math.min(limit, value));
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.switchIndex = 0;
        this.firstSeenAt = 0L;
        this.noisePhase = 0.0f;
        if (this.holdingSword()) {
            this.stopBlock();
        }
    }
}
