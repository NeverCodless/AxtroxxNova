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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura Multi，移植自 Augustus 的 Multi 攻击模式：
 * 同一 tick 对范围内最多 MaxTargets 个目标依次发攻击包，适合多目标近战。
 * 与 KillAura - Augustus、KillAura Range、KillAura Single 独立。
 */
@ModuleInfo(aliases = {"KillAura Multi - Augustus"}, description = "多目标同时攻击（Augustus Multi 变体）", category = Category.COMBAT)
public final class KillAuraMultiAugustus extends Module {

    private final NumberValue range = new NumberValue("Range", this, 3.2, 1.0, 6.0, 0.1);
    private final NumberValue maxTargets = new NumberValue("Max Targets", this, 3.0, 1.0, 10.0, 1.0);
    private final NumberValue aps = new NumberValue("APS", this, 10.0, 1.0, 20.0, 0.5);
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 30.0, 360.0, 1.0);
    private final NumberValue aimSpeed = new NumberValue("Aim Speed", this, 180.0, 1.0, 360.0, 1.0);
    private final ModeValue aimPosition = new ModeValue("Aim Position", this)
            .add(new SubMode("Head")).add(new SubMode("Torso")).add(new SubMode("Nearest")).setDefault("Torso");
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);

    private final List<EntityLivingBase> buffer = new ArrayList<>();
    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || !this.holdingWeapon()) {
            return;
        }
        List<EntityLivingBase> targets = this.collect();
        if (targets.isEmpty() || System.currentTimeMillis() - this.lastAttack < 1000.0 / this.aps.wo().doubleValue()) {
            return;
        }
        this.lastAttack = System.currentTimeMillis();
        this.rotate(targets.get(0));
        int limit = Math.min(targets.size(), this.maxTargets.wo().intValue());
        for (int i = 0; i < limit; i++) {
            EntityLivingBase target = targets.get(i);
            if (aEg.thePlayer.getDistanceToEntity(target) <= this.range.wo().doubleValue()) {
                aEg.playerController.attackEntity(aEg.thePlayer, target);
                aEg.thePlayer.swingItem();
            }
        }
    };

    private List<EntityLivingBase> collect() {
        this.buffer.clear();
        double rangeSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > rangeSq || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (!this.players.wo() || FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (!this.mobs.wo() || !(((EntityLivingBase) (entity)) instanceof EntityMob)) {
                continue;
            }
            float yaw = (float)Math.toDegrees(Math.atan2(((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ, ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX)) - 90.0F;
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.fov.wo().floatValue()) {
                this.buffer.add(((EntityLivingBase) (entity)));
            }
        }
        if (this.buffer.size() > 1) {
            this.buffer.sort(Comparator.comparingDouble(living -> living.getDistanceSqToEntity(aEg.thePlayer)));
        }
        return this.buffer;
    }

    private void rotate(EntityLivingBase entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double x;
        double y;
        double z;
        switch (this.aimPosition.wo().getName()) {
            case "Head": {
                x = entity.posX;
                y = entity.posY + entity.getEyeHeight() * 0.9;
                z = entity.posZ;
            
                break;
            }
            case "Nearest": {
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
        RotationComponent.setRotations(new Vector2f(
                (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F,
                (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))),
                this.aimSpeed.wo().doubleValue(), MovementFix.NORMAL);
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }
}