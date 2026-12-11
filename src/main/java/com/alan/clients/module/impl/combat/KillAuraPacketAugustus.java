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
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura Packet，移植自 Augustus AttackMode=Packet：
 * 不调用 playerController.attackEntity，而是直接发 C02 ATTACK 包并挥手，
 * 适合需要绕过本地攻击流程的场景。与其它 KillAura 变体独立。
 */
@ModuleInfo(aliases = {"KillAura Packet - Augustus"}, description = "纯发包攻击 KillAura（Augustus 变体）", category = Category.COMBAT)
public final class KillAuraPacketAugustus extends Module {

    private final NumberValue range = new NumberValue("Range", this, 3.2, 1.0, 6.0, 0.1);
    private final NumberValue aps = new NumberValue("APS", this, 12.0, 1.0, 20.0, 0.5);
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 30.0, 360.0, 1.0);
    private final NumberValue aimSpeed = new NumberValue("Aim Speed", this, 180.0, 1.0, 360.0, 1.0);
    private final ModeValue aimPosition = new ModeValue("Aim Position", this)
            .add(new SubMode("Head")).add(new SubMode("Torso")).add(new SubMode("Nearest")).setDefault("Torso");
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);

    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        EntityLivingBase target = this.select();
        if (target == null) {
            return;
        }
        this.rotate(target);
        if (aEg.thePlayer.getDistanceToEntity(target) <= this.range.wo().doubleValue()
                && System.currentTimeMillis() - this.lastAttack >= 1000.0 / this.aps.wo().doubleValue()) {
            this.lastAttack = System.currentTimeMillis();
            aEg.thePlayer.swingItem();
            PacketUtil.sendNoEvent(new C02PacketUseEntity(target, C02PacketUseEntity.Action.ATTACK));
        }
    };

    private EntityLivingBase select() {
        double maxSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        EntityLivingBase best = null;
        double bestSq = maxSq;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > bestSq || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (!this.players.wo() || FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (!this.mobs.wo() || !(((EntityLivingBase) (entity)) instanceof EntityMob)) {
                continue;
            }
            if (!aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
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
}