package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * Reach，移植自 RavenB4：
 * 每 tick 在 Min/Max 随机距离做实体射线，直接覆盖 objectMouseOver/pointedEntity；
 * 支持武器、移动、疾跑、穿方块过滤。与现有 Reach/LegitReach 的命中算法不同。
 */
@ModuleInfo(aliases = {"Reach - RavenB4"}, description = "随机距离实体 Reach（移植自 RavenB4）", category = Category.COMBAT)
public final class ReachRavenB4 extends Module {

    private final NumberValue min = new NumberValue("Min", this, 3.0, 2.0, 6.0, 0.05);
    private final NumberValue max = new NumberValue("Max", this, 3.2, 2.0, 6.0, 0.05);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);
    private final BooleanValue movingOnly = new BooleanValue("Moving only", this, false);
    private final BooleanValue sprintOnly = new BooleanValue("Sprint only", this, false);
    private final BooleanValue hitThroughBlocks = new BooleanValue("Hit through blocks", this, false);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.weaponOnly.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return;
            }
        }
        if (this.movingOnly.wo() && aEg.thePlayer.moveForward == 0.0F && aEg.thePlayer.moveStrafing == 0.0F) {
            return;
        }
        if (this.sprintOnly.wo() && !aEg.thePlayer.isSprinting()) {
            return;
        }
        if (!this.hitThroughBlocks.wo() && aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        double low = Math.min(this.min.wo().doubleValue(), this.max.wo().doubleValue());
        double high = Math.max(this.min.wo().doubleValue(), this.max.wo().doubleValue());
        double distance = low + ThreadLocalRandom.current().nextDouble() * (high - low);
        Entity viewer = aEg.getRenderViewEntity();
        if (viewer == null) {
            return;
        }
        Vec3 eyes = viewer.getPositionEyes(1.0F);
        // MC Entity#getVectorForRotation：look=(-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))；
        // 之前用 -yaw-180 推导，X/Y 都对但 Z 符号反，射线会落到沿 Z 轴的镜像方向
        float yaw = (float)Math.toRadians(aEg.thePlayer.pl);
        float pitch = (float)Math.toRadians(aEg.thePlayer.rotationPitch);
        float cosPitch = MathHelper.cos(pitch);
        Vec3 look = new Vec3(-MathHelper.sin(yaw) * cosPitch, -MathHelper.sin(pitch), MathHelper.cos(yaw) * cosPitch);
        Vec3 end = eyes.addVector(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance);
        AxisAlignedBB scan = viewer.getEntityBoundingBox().addCoord(look.xCoord * distance, look.yCoord * distance, look.zCoord * distance)
                .expand(1.0, 1.0, 1.0);
        Entity found = null;
        Vec3 hitVec = null;
        double best = distance;
        for (Entity entity : aEg.theWorld.getEntitiesWithinAABBExcludingEntity(viewer, scan)) {
            if (!entity.canBeCollidedWith()) {
                continue;
            }
            float border = entity.getCollisionBorderSize();
            AxisAlignedBB box = entity.getEntityBoundingBox().expand(border, border, border);
            MovingObjectPosition intercept = box.calculateIntercept(eyes, end);
            if (box.isVecInside(eyes)) {
                if (!(0.0 < best) && best != 0.0) {
                    continue;
                }
                found = entity;
                hitVec = intercept == null ? eyes : intercept.hitVec;
                best = 0.0;
                continue;
            }
            if (intercept == null) {
                continue;
            }
            double hitDistance = eyes.distanceTo(intercept.hitVec);
            if (!(hitDistance < best) && best != 0.0) {
                continue;
            }
            if (entity == viewer.ridingEntity && best != 0.0) {
                continue;
            }
            found = entity;
            hitVec = intercept.hitVec;
            best = hitDistance;
        }
        if (found == null || hitVec == null || !(found instanceof EntityLivingBase) && !(found instanceof EntityItemFrame)) {
            return;
        }
        aEg.objectMouseOver = new MovingObjectPosition(found, hitVec);
        aEg.pointedEntity = found;
    };
}