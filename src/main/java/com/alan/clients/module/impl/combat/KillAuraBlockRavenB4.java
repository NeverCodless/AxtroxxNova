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
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura Block，移植自 RavenB4 KillAura 的 AutoBlock 思路：
 * 目标在 BlockRange 内持剑按住右键格挡，进入 AttackRange 且 APS 到点时松开右键攻击，
 * 然后立刻继续格挡。与 KillAura - RavenB4 / Switch / Legit 独立。
 */
@ModuleInfo(aliases = {"KillAura Block - RavenB4"}, description = "格挡型 KillAura（RavenB4 变体）", category = Category.COMBAT)
public final class KillAuraBlockRavenB4 extends Module {

    private final NumberValue attackRange = new NumberValue("Attack Range", this, 3.0, 1.0, 6.0, 0.1);
    private final NumberValue blockRange = new NumberValue("Block Range", this, 5.0, 1.0, 8.0, 0.1);
    private final NumberValue aps = new NumberValue("APS", this, 10.0, 1.0, 20.0, 0.5);
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 30.0, 360.0, 1.0);
    private final BooleanValue players = new BooleanValue("Players", this, true);

    private long lastAttack;
    private boolean blocking;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemSword)) {
            this.stopBlock();
            return;
        }
        EntityLivingBase target = this.select();
        if (target == null || aEg.thePlayer.getDistanceToEntity(target) > this.blockRange.wo().doubleValue()) {
            this.stopBlock();
            return;
        }
        this.rotate(target);
        double distance = aEg.thePlayer.getDistanceToEntity(target);
        if (distance <= this.attackRange.wo().doubleValue()
                && System.currentTimeMillis() - this.lastAttack >= 1000.0 / this.aps.wo().doubleValue()) {
            this.stopBlock();
            this.lastAttack = System.currentTimeMillis();
            aEg.playerController.attackEntity(aEg.thePlayer, target);
            aEg.thePlayer.swingItem();
        }
        this.startBlock();
    };

    private void startBlock() {
        KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), true);
        if (!this.blocking) {
            KeyBinding.onTick(aEg.gameSettings.cgI.getKeyCode());
            this.blocking = true;
        }
    }

    private void stopBlock() {
        if (this.blocking && aEg.thePlayer != null) {
            KeyBinding.setKeyBindState(aEg.gameSettings.cgI.getKeyCode(), GameSettings.isKeyDown(aEg.gameSettings.cgI));
            this.blocking = false;
        }
    }

    private EntityLivingBase select() {
        double maxSq = this.blockRange.wo().doubleValue() * this.blockRange.wo().doubleValue();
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
            }
            float yaw = (float)Math.toDegrees(Math.atan2(((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ, ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX)) - 90.0F;
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.fov.wo().floatValue()) {
                bestSq = ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer);
                best = ((EntityLivingBase) (entity));
            }
        }
        return best;
    }

    private void rotate(EntityLivingBase entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double x = MathHelper.clamp_double(aEg.thePlayer.posX, box.minX, box.maxX);
        double y = MathHelper.clamp_double(aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), box.minY, box.maxY);
        double z = MathHelper.clamp_double(aEg.thePlayer.posZ, box.minZ, box.maxZ);
        if (x == aEg.thePlayer.posX && z == aEg.thePlayer.posZ) {
            x = (box.minX + box.maxX) * 0.5;
            z = (box.minZ + box.maxZ) * 0.5;
        }
        double dx = x - aEg.thePlayer.posX;
        double dy = y - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = z - aEg.thePlayer.posZ;
        RotationComponent.setRotations(new Vector2f(
                (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F,
                (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))),
                180.0, MovementFix.NORMAL);
    }

    @Override
    public void onDisable() {
        this.stopBlock();
    }
}