package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItemFrame;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * Reach Combat，移植自 Slinky：
 * 每次攻击启动 9 tick 冷却，冷却低于 ActivateTime 后才把 objectMouseOver 扩到 Distance；
 * 可要求疾跑。与 ghost 分类的 ReachSlinky、RavenB4 随机 Reach 是不同变体。
 */
@ModuleInfo(aliases = {"Reach Combat - Slinky"}, description = "攻击冷却门控 Reach（移植自 Slinky）", category = Category.COMBAT)
public final class ReachCombatSlinky extends Module {

    private final NumberValue distance = new NumberValue("Distance", this, 4.0, 3.0, 6.0, 0.05);
    private final NumberValue activateTime = new NumberValue("Activate Time", this, 5.0, 0.0, 9.0, 1.0);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, true);

    private int cooldown;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> this.cooldown = 9;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        if (this.cooldown >= this.activateTime.wo().intValue()
                || this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return;
        }
        double reach = this.distance.wo().doubleValue();
        Vec3 eyes = aEg.thePlayer.getPositionEyes(1.0F);
        // MC Entity#getVectorForRotation：look=(-sin(yaw)cos(pitch), -sin(pitch), cos(yaw)cos(pitch))；
        // 之前用 -yaw-180 推导，X/Y 都对但 Z 符号反，射线会落到沿 Z 轴的镜像方向
        float yaw = (float)Math.toRadians(aEg.thePlayer.pl);
        float pitch = (float)Math.toRadians(aEg.thePlayer.rotationPitch);
        float cosPitch = MathHelper.cos(pitch);
        Vec3 look = new Vec3(-MathHelper.sin(yaw) * cosPitch, -MathHelper.sin(pitch), MathHelper.cos(yaw) * cosPitch);
        Vec3 end = eyes.addVector(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach);
        AxisAlignedBB scan = aEg.thePlayer.getEntityBoundingBox().addCoord(look.xCoord * reach, look.yCoord * reach, look.zCoord * reach)
                .expand(1.0, 1.0, 1.0);
        Entity found = null;
        Vec3 hitVec = null;
        double best = reach;
        for (Entity entity : aEg.theWorld.getEntitiesWithinAABBExcludingEntity(aEg.thePlayer, scan)) {
            if (!entity.canBeCollidedWith()) {
                continue;
            }
            float border = entity.getCollisionBorderSize();
            AxisAlignedBB box = entity.getEntityBoundingBox().expand(border, border, border);
            MovingObjectPosition hit = box.calculateIntercept(eyes, end);
            if (hit == null) {
                continue;
            }
            double value = eyes.distanceTo(hit.hitVec);
            if (value < best) {
                best = value;
                found = entity;
                hitVec = hit.hitVec;
            }
        }
        if (found == null || hitVec == null || !(found instanceof EntityLivingBase) && !(found instanceof EntityItemFrame)) {
            return;
        }
        aEg.objectMouseOver = new MovingObjectPosition(found, hitVec);
        aEg.pointedEntity = found;
    };

    @Override
    public void onDisable() {
        this.cooldown = 0;
    }
}