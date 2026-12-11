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
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura，移植自 Augustus：
 * 保留范围迟滞（Min/Max range）、FOV yaw/pitch、hitbox 百分比瞄准、排序、Silent/Lock/None 旋转；
 * APS 带 ±15% 随机。源的点击模式分布、AI/ONNX、复杂 MoveFix、AutoBlock、TargetHUD 未复刻。
 */
@ModuleInfo(aliases = {"KillAura Range - Augustus"}, description = "范围迟滞战斗循环（移植自 Augustus）", category = Category.COMBAT)
public final class KillAuraRangeAugustus extends Module {

    private final NumberValue aps = new NumberValue("APS", this, 12.0, 1.0, 20.0, 0.5);
    private final NumberValue minRange = new NumberValue("Min Range", this, 3.0, 1.0, 6.0, 0.1);
    private final NumberValue maxRange = new NumberValue("Max Range", this, 4.5, 1.0, 8.0, 0.1);
    private final NumberValue yawFov = new NumberValue("Yaw FOV", this, 180.0, 1.0, 360.0, 1.0);
    private final NumberValue pitchFov = new NumberValue("Pitch FOV", this, 90.0, 1.0, 180.0, 1.0);
    private final NumberValue aimSpeed = new NumberValue("Aim Speed", this, 180.0, 1.0, 360.0, 1.0);
    private final NumberValue hitboxHorizontal = new NumberValue("Hitbox Horizontal", this, 0.5, 0.0, 1.0, 0.05);
    private final NumberValue hitboxVertical = new NumberValue("Hitbox Vertical", this, 0.5, 0.0, 1.0, 0.05);
    private final ModeValue rotationMode = new ModeValue("Rotation Mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Lock view")).add(new SubMode("None")).setDefault("Silent");
    private final ModeValue sort = new ModeValue("Sort", this)
            .add(new SubMode("Distance")).add(new SubMode("Health")).add(new SubMode("Hurt Time")).add(new SubMode("Yaw"))
            .setDefault("Distance");
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, true);
    private final BooleanValue invisibles = new BooleanValue("Invisibles", this, false);
    private final BooleanValue throughWalls = new BooleanValue("Through walls", this, false);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);

    private EntityLivingBase target;
    private double currentRange;
    private long lastAttack;

    @Override
    public void onEnable() {
        this.currentRange = this.maxRange.wo().doubleValue();
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.weaponOnly.wo() && !this.holdingWeapon()) {
            this.target = null;
            return;
        }
        if (this.target != null && this.valid(this.target)) {
            double distance = aEg.thePlayer.getDistanceToEntity(this.target);
            if (distance > this.maxRange.wo().doubleValue()) {
                this.target = null;
            } else if (distance < this.minRange.wo().doubleValue()) {
                this.currentRange = this.maxRange.wo().doubleValue();
            }
        } else {
            this.target = null;
        }
        if (this.target == null) {
            this.target = this.selectTarget();
            this.currentRange = this.maxRange.wo().doubleValue();
        }
        if (this.target == null) {
            return;
        }
        this.rotate();
        if (aEg.thePlayer.getDistanceToEntity(this.target) <= this.currentRange
                && System.currentTimeMillis() - this.lastAttack >= 1000.0 / (this.aps.wo().doubleValue() * (0.85 + ThreadLocalRandom.current().nextDouble() * 0.3))) {
            this.lastAttack = System.currentTimeMillis();
            aEg.playerController.attackEntity(aEg.thePlayer, this.target);
            aEg.thePlayer.swingItem();
        }
    };

    private EntityLivingBase selectTarget() {
        double maxSq = this.maxRange.wo().doubleValue() * this.maxRange.wo().doubleValue();
        double bestScore = Double.MAX_VALUE;
        EntityLivingBase best = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || !this.valid(((EntityLivingBase) (entity)))
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > maxSq) {
                continue;
            }
                        double axtroxx$switch0;
            switch ((this.sort.wo().getName())) {
                case "Health":
                    axtroxx$switch0 = ((EntityLivingBase) (entity)).getHealth();
                    break;
                case "Hurt Time":
                    axtroxx$switch0 = ((EntityLivingBase) (entity)).hurtTime;
                    break;
                case "Yaw":
                    axtroxx$switch0 = Math.abs(MathHelper.wrapAngleTo180_float(this.yawTo(((EntityLivingBase) (entity))) - aEg.thePlayer.pl));
                    break;
                default:
                    axtroxx$switch0 = ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer);
                    break;
            }
double score = axtroxx$switch0;
            if (score < bestScore) {
                bestScore = score;
                best = ((EntityLivingBase) (entity));
            }
        }
        return best;
    }

    private boolean valid(EntityLivingBase living) {
        if (living == aEg.thePlayer || living.isDead || !this.invisibles.wo() && living.isInvisible()
                || Client.a.getBotManager().a(living)) {
            return false;
        }
        if (living instanceof EntityPlayer) {
            if (!this.players.wo() || FriendManager.isFriend(((EntityPlayer) (living)).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (living)))) {
                return false;
            }
        } else if (!this.mobs.wo() || !(living instanceof EntityMob)) {
            return false;
        }
        if (!this.throughWalls.wo() && !aEg.thePlayer.canEntityBeSeen(living)) {
            return false;
        }
        AxisAlignedBB box = living.getEntityBoundingBox();
        double x = box.minX + (box.maxX - box.minX) * this.hitboxHorizontal.wo().doubleValue();
        double y = box.minY + (box.maxY - box.minY) * this.hitboxVertical.wo().doubleValue();
        double z = box.minZ + (box.maxZ - box.minZ) * this.hitboxHorizontal.wo().doubleValue();
        double dx = x - aEg.thePlayer.posX;
        double dy = y - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = z - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.yawFov.wo().floatValue()
                && Math.abs(pitch - aEg.thePlayer.rotationPitch) <= this.pitchFov.wo().floatValue();
    }

    private void rotate() {
        AxisAlignedBB box = this.target.getEntityBoundingBox();
        double x = box.minX + (box.maxX - box.minX) * this.hitboxHorizontal.wo().doubleValue();
        double y = box.minY + (box.maxY - box.minY) * this.hitboxVertical.wo().doubleValue();
        double z = box.minZ + (box.maxZ - box.minZ) * this.hitboxHorizontal.wo().doubleValue();
        double dx = x - aEg.thePlayer.posX;
        double dy = y - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = z - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        String mode = this.rotationMode.wo().getName();
        if ("Silent".equals(mode)) {
            RotationComponent.setRotations(new Vector2f(yaw, pitch), this.aimSpeed.wo().doubleValue(), MovementFix.NORMAL);
        } else if ("Lock view".equals(mode)) {
            aEg.thePlayer.pl += MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl) * 0.25F;
            aEg.thePlayer.rotationPitch += (pitch - aEg.thePlayer.rotationPitch) * 0.25F;
        }
    }

    private float yawTo(EntityLivingBase entity) {
        return (float)Math.toDegrees(Math.atan2(entity.posZ - aEg.thePlayer.posZ, entity.posX - aEg.thePlayer.posX)) - 90.0F;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}