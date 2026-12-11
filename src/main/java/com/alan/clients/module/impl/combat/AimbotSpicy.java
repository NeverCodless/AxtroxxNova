package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;

/** Aimbot - Spicy：逐实体计算角度差并直接增量修正视角，无目标排序。 */
@ModuleInfo(aliases = {"Aimbot - Spicy"}, description = "自动瞄准（移植自 Spicy）", category = Category.COMBAT)
public final class AimbotSpicy extends Module {
    private final NumberValue range = new NumberValue("Range", this, 3.0, 1.0, 6.0, 0.1);
    private final NumberValue smooth = new NumberValue("Smooth", this, 1.0, 0.1, 5.0, 0.1);
    private final NumberValue degrees = new NumberValue("Degrees", this, 9999999.0, 10.0, 9999999.0, 1.0);

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !aEg.thePlayer.isEntityAlive()) {
            return;
        }
        float yaw = aEg.thePlayer.pl;
        float pitch = aEg.thePlayer.rotationPitch;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || !this.valid(((EntityLivingBase) (entity)))) {
                continue;
            }
            yaw += this.yawChange(((EntityLivingBase) (entity))) / this.smooth.wo().floatValue();
            pitch += this.pitchChange(((EntityLivingBase) (entity))) / this.smooth.wo().floatValue();
        }
        event.setYaw(yaw);
        event.setPitch(pitch);
        aEg.thePlayer.rotationYawHead = yaw;
    };

    private boolean valid(EntityLivingBase entity) {
        if (!aEg.thePlayer.isEntityAlive() || !entity.isEntityAlive()) {
            return false;
        }
        double range = aEg.thePlayer.canEntityBeSeen(entity) ? this.range.wo().doubleValue() : 3.0;
        if (aEg.thePlayer.getDistanceToEntity(entity) > range) {
            return false;
        }
        double dx = entity.posX - aEg.thePlayer.posX;
        double dz = entity.posZ - aEg.thePlayer.posZ;
        double dy = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight() - (entity.posY + entity.getEyeHeight());
        float targetYaw = (float)(Math.atan2(dz, dx) * 180.0 / Math.PI) - 90.0F;
        float targetPitch = (float)(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0 / Math.PI);
        double yawDiff = Math.abs(MathHelper.wrapAngleTo180_float(targetYaw - aEg.thePlayer.pl % 360.0F));
        double pitchDiff = Math.abs(MathHelper.wrapAngleTo180_float(targetPitch - aEg.thePlayer.rotationPitch % 360.0F));
        if (Math.sqrt(yawDiff * yawDiff + pitchDiff * pitchDiff) > this.degrees.wo().doubleValue()) {
            return false;
        }
        return !(entity instanceof EntityPlayer) || !FriendManager.isFriend(((EntityPlayer) (entity)).getName());
    }

    private float pitchChange(EntityLivingBase entity) {
        double dx = entity.posX - aEg.thePlayer.posX;
        double dz = entity.posZ - aEg.thePlayer.posZ;
        double dy = entity.posY - 2.2 + entity.getEyeHeight() - aEg.thePlayer.posY;
        double horizontal = MathHelper.sqrt_double(dx * dx + dz * dz);
        double pitch = -Math.toDegrees(Math.atan(dy / horizontal));
        return -MathHelper.wrapAngleTo180_float(aEg.thePlayer.rotationPitch - (float)pitch) - 2.5F;
    }

    private float yawChange(EntityLivingBase entity) {
        double dx = entity.posX - aEg.thePlayer.posX;
        double dz = entity.posZ - aEg.thePlayer.posZ;
        double yaw;
        if (dz < 0.0 && dx < 0.0) {
            yaw = 90.0 + Math.toDegrees(Math.atan(dz / dx));
        } else if (dz < 0.0 && dx > 0.0) {
            yaw = -90.0 + Math.toDegrees(Math.atan(dz / dx));
        } else {
            yaw = Math.toDegrees(-Math.atan(dx / dz));
        }
        return MathHelper.wrapAngleTo180_float(-(aEg.thePlayer.pl - (float)yaw));
    }
}