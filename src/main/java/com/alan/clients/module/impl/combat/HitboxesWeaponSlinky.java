package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * Hitboxes Weapon，移植自 Slinky Hitboxes 的武器限定变体：
 * 仅在持剑/斧时把实体包围盒按 Expand 扩张重算 objectMouseOver。
 * 与 Hitboxes - Slinky（无武器条件）独立。
 */
@ModuleInfo(aliases = {"Hitboxes Weapon - Slinky"}, description = "持武器时扩大命中盒（Slinky Weapon 变体）", category = Category.COMBAT)
public final class HitboxesWeaponSlinky extends Module {

    private final NumberValue expand = new NumberValue("Expand", this, 0.1, 0.0, 1.0, 0.01);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.requireWeapon.wo() && !this.holdingWeapon()) {
            return;
        }
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        // MC Entity#getVectorForRotation：look=(-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))；
        // 之前用 -yaw-180 推导，X/Y 都对但 Z 符号反，射线会落到沿 Z 轴的镜像方向
        float yaw = (float)Math.toRadians(aEg.thePlayer.pl);
        float pitch = (float)Math.toRadians(aEg.thePlayer.rotationPitch);
        float cosPitch = MathHelper.cos(pitch);
        Vec3 look = new Vec3(-MathHelper.sin(yaw) * cosPitch, -MathHelper.sin(pitch), MathHelper.cos(yaw) * cosPitch);
        Vec3 end = eyes.addVector(look.xCoord * 3.0, look.yCoord * 3.0, look.zCoord * 3.0);
        AxisAlignedBB scan = aEg.thePlayer.getEntityBoundingBox().addCoord(look.xCoord * 3.0, look.yCoord * 3.0, look.zCoord * 3.0)
                .expand(1.0, 1.0, 1.0);
        EntityLivingBase best = null;
        Vec3 bestVec = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : aEg.theWorld.getEntitiesWithinAABBExcludingEntity(aEg.thePlayer, scan)) {
            if (!(entity instanceof EntityLivingBase) || !entity.canBeCollidedWith() || ((EntityLivingBase) (entity)).isDead) {
                continue;
            }
            double amount = this.expand.wo().doubleValue();
            AxisAlignedBB box = ((EntityLivingBase) (entity)).getEntityBoundingBox().expand(amount, amount, amount);
            MovingObjectPosition hit = box.calculateIntercept(eyes, end);
            if (hit == null) {
                continue;
            }
            double distance = eyes.distanceTo(hit.hitVec);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = ((EntityLivingBase) (entity));
                bestVec = hit.hitVec;
            }
        }
        if (best == null || bestVec == null) {
            return;
        }
        MovingObjectPosition block = aEg.theWorld.rayTraceBlocks(eyes, bestVec, false, false, false);
        if (block != null && block.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
                && eyes.distanceTo(block.hitVec) < bestDistance) {
            return;
        }
        aEg.objectMouseOver = new MovingObjectPosition(best, bestVec);
        aEg.pointedEntity = best;
    };

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }
}