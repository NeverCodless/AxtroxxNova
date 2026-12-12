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
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBow;
import net.minecraft.util.MathHelper;

/**
 * BowAimbot Old，移植自 Augustus Old 模式：
 * 距离/1.75 预测 tick，再按距离*0.11 压俯角；满蓄力自动松弓。
 * 与 BowAimbot - Augustus（Old/New 合体）、BowAimbot New - Augustus 独立。
 */
@ModuleInfo(aliases = {"BowAimbot Old - Augustus"}, description = "旧式俯角弓自瞄（Augustus Old 变体）", category = Category.COMBAT)
public final class BowAimbotOldAugustus extends Module {

    private final NumberValue fovYaw = new NumberValue("FOV Yaw", this, 90.0, 0.0, 180.0, 1.0);
    private final NumberValue fovPitch = new NumberValue("FOV Pitch", this, 90.0, 0.0, 180.0, 1.0);
    private final ModeValue moveFix = new ModeValue("Move Fix", this)
            .add(new SubMode("None")).add(new SubMode("Default")).add(new SubMode("Advanced")).setDefault("Default");
    private final BooleanValue autoShoot = new BooleanValue("Auto Shoot", this, true);

    private EntityLivingBase target;
    private int aimTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || !aEg.gameSettings.cgI.isKeyDown() || aEg.thePlayer.getHeldItem() == null
                || !(aEg.thePlayer.getHeldItem().getItem() instanceof ItemBow) || !this.hasArrows()) {
            this.target = null;
            this.aimTicks = 0;
            return;
        }
        this.target = this.findTarget();
        if (this.target == null) {
            this.aimTicks = 0;
            return;
        }
                MovementFix axtroxx$switch0;
        switch ((this.moveFix.wo().getName())) {
            case "None":
                axtroxx$switch0 = MovementFix.OFF;
                break;
            case "Advanced":
                axtroxx$switch0 = MovementFix.TRADITIONAL;
                break;
            default:
                axtroxx$switch0 = MovementFix.NORMAL;
                break;
        }
MovementFix fix = axtroxx$switch0;
        RotationComponent.setRotations(this.calculate(), 180.0F, fix);
        this.aimTicks++;
        if (this.autoShoot.wo() && this.aimTicks > 1 && aEg.thePlayer.getItemInUseCount() <= 1) {
            aEg.thePlayer.stopUsingItem();
            aEg.gameSettings.cgI.setPressed(false);
            this.aimTicks = 0;
        }
    };

    private EntityLivingBase findTarget() {
        double bestAngle = Double.MAX_VALUE;
        EntityLivingBase best = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceToEntity(aEg.thePlayer) > 80.0 || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer
                    && (FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity))))))) {
                continue;
            }
            if (!aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
                continue;
            }
            double dx = ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX;
            double dy = ((EntityLivingBase) (entity)).posY + ((EntityLivingBase) (entity)).getEyeHeight() - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
            double dz = ((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ;
            float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            float yawDiff = MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl);
            float pitchDiff = pitch - aEg.thePlayer.rotationPitch;
            if (Math.abs(yawDiff) > this.fovYaw.wo().floatValue() || Math.abs(pitchDiff) > this.fovPitch.wo().floatValue()) {
                continue;
            }
            double angle = Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff);
            if (angle < bestAngle) {
                bestAngle = angle;
                best = ((EntityLivingBase) (entity));
            }
        }
        return best;
    }

    private Vector2f calculate() {
        double distance = aEg.thePlayer.getDistanceToEntity(this.target);
        int ticks = (int)(distance / 1.75);
        double x = this.target.posX + (this.target.posX - this.target.lastTickPosX) * ticks;
        double y = this.target.posY + this.target.getEyeHeight() + (this.target.posY - this.target.lastTickPosY) * ticks;
        double z = this.target.posZ + (this.target.posZ - this.target.lastTickPosZ) * ticks;
        double dx = x - aEg.thePlayer.posX;
        double dy = y - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = z - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        double adjusted = distance > 30.0 ? distance + (distance - 30.0) * 0.75 : distance;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))) - (float)adjusted * 0.11F;
        return new Vector2f(yaw, MathHelper.clamp_float(pitch, -90.0F, 90.0F));
    }

    private boolean hasArrows() {
        for (net.minecraft.item.ItemStack stack : aEg.thePlayer.inventory.mainInventory) {
            if (stack != null && stack.getItem() == Items.arrow) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onDisable() {
        this.target = null;
        // autoShoot 会强制松开右键，关闭时按物理输入还原
        if (aEg.gameSettings != null && aEg.gameSettings.cgI != null) {
            aEg.gameSettings.cgI.setPressed(net.minecraft.client.settings.GameSettings.isKeyDown(aEg.gameSettings.cgI));
        }
    }
}