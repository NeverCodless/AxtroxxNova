package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * Hitboxes，移植自 Slinky C++：
 * 每 tick 用向各方向扩张 Expand 的实体包围盒重算 objectMouseOver，让准星更容易落到玩家身上。
 * 与 RavenB4 Hitbox（左键触发扩大命中攻击）不同，这个持续影响原版选取。
 */
@ModuleInfo(aliases = {"Hitboxes - Slinky"}, description = "持续扩大实体命中盒（移植自 Slinky）", category = Category.COMBAT)
public final class HitboxesSlinky extends Module {

    private final NumberValue expand = new NumberValue("Expand", this, 0.1, 0.0, 1.0, 0.01);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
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
}