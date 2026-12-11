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
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura Single，移植自 Augustus：
 * 单目标模式：始终选最近合法目标，首次锁定后等待 Reaction Time 再攻击，
 * 瞄准点可选 Head/BestHitVec/NearestHitVec。与 KillAura - Augustus（切换/随机化完整版）
 * 和 KillAura Range - Augustus（范围迟滞）是独立变体。
 */
@ModuleInfo(aliases = {"KillAura Single - Augustus"}, description = "单目标反应延迟 KillAura（Augustus 变体）", category = Category.COMBAT)
public final class KillAuraSingleAugustus extends Module {

    private final NumberValue range = new NumberValue("Range", this, 3.2, 1.0, 6.0, 0.1);
    private final NumberValue preAimRange = new NumberValue("Pre Aim Range", this, 6.0, 0.0, 15.0, 0.1);
    private final NumberValue aimSpeed = new NumberValue("Aim Speed", this, 75.0, 1.0, 100.0, 1.0);
    private final NumberValue reactionTime = new NumberValue("Reaction Time", this, 2.0, 0.0, 6.0, 0.1);
    private final NumberValue aps = new NumberValue("APS", this, 12.0, 1.0, 20.0, 0.5);
    private final NumberValue fov = new NumberValue("FOV", this, 360.0, 30.0, 360.0, 1.0);
    private final ModeValue rotationMode = new ModeValue("Rotation Mode", this)
            .add(new SubMode("Head")).add(new SubMode("Best HitVec")).add(new SubMode("Nearest HitVec")).setDefault("Best HitVec");
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, false);
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, true);
    private final BooleanValue animals = new BooleanValue("Animals", this, false);

    private EntityLivingBase target;
    private long targetSince;
    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.target = null;
            return;
        }
        EntityLivingBase next = this.select();
        if (next != this.target) {
            this.target = next;
            this.targetSince = System.currentTimeMillis();
        }
        if (this.target == null) {
            return;
        }
        if (System.currentTimeMillis() - this.targetSince < this.reactionTime.wo().doubleValue() * 50.0) {
            return;
        }
        this.rotate(this.target);
        if (aEg.thePlayer.getDistanceToEntity(this.target) <= this.range.wo().doubleValue()
                && System.currentTimeMillis() - this.lastAttack >= 1000.0 / (this.aps.wo().doubleValue() * (0.85 + ThreadLocalRandom.current().nextDouble() * 0.3))) {
            this.lastAttack = System.currentTimeMillis();
            aEg.playerController.attackEntity(aEg.thePlayer, this.target);
            aEg.thePlayer.swingItem();
        }
    };

    private EntityLivingBase select() {
        double bestSq = this.preAimRange.wo().doubleValue() * this.preAimRange.wo().doubleValue();
        EntityLivingBase best = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > bestSq || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (!this.players.wo() || FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (((EntityLivingBase) (entity)) instanceof EntityMob) {
                if (!this.mobs.wo()) {
                    continue;
                }
            } else if (((EntityLivingBase) (entity)) instanceof EntityAnimal) {
                if (!this.animals.wo()) {
                    continue;
                }
            } else {
                continue;
            }
            if (!this.throughWalls.wo() && !aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
                continue;
            }
            float yaw = (float)Math.toDegrees(Math.atan2(((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ, ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX)) - 90.0F;
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) > this.fov.wo().floatValue()) {
                continue;
            }
            bestSq = ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer);
            best = ((EntityLivingBase) (entity));
        }
        return best;
    }

    private void rotate(EntityLivingBase entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double x;
        double y;
        double z;
        switch (this.rotationMode.wo().getName()) {
            case "Head": {
                x = entity.posX;
                y = entity.posY + entity.getEyeHeight() * 0.9;
                z = entity.posZ;
            
                break;
            }
            case "Nearest HitVec": {
                x = MathHelper.clamp_double(aEg.thePlayer.posX, box.minX, box.maxX);
                y = MathHelper.clamp_double(aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), box.minY, box.maxY);
                z = MathHelper.clamp_double(aEg.thePlayer.posZ, box.minZ, box.maxZ);
            
                break;
            }
            default: {
                x = (box.minX + box.maxX) * 0.5;
                y = (box.minY + box.maxY) * 0.5;
                z = (box.minZ + box.maxZ) * 0.5;
            
                break;
            }
        }
        double dx = x - aEg.thePlayer.posX;
        double dy = y - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = z - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        RotationComponent.setRotations(new Vector2f(yaw, pitch), this.aimSpeed.wo().doubleValue() * 2.0, MovementFix.NORMAL);
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}