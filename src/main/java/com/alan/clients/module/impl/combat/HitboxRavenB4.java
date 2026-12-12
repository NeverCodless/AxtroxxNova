package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MouseButtonEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.input.Mouse;

/**
 * Hitbox，移植自 RavenB4：
 * 左键按下且准星没锁实体时，用扩大 collisionBorder 的 hitbox 重新射线找目标，下一 tick 直接攻击。
 * 支持玩家限定、武器限定、显示修改后的 hitbox；好友过滤保留。
 */
@ModuleInfo(aliases = {"Hitbox - RavenB4"}, description = "扩大命中盒攻击（移植自 RavenB4）", category = Category.COMBAT)
public final class HitboxRavenB4 extends Module {

    private final NumberValue multiplier = new NumberValue("Multiplier", this, 1.0, 0.0, 2.0, 0.1);
    private final BooleanValue playersOnly = new BooleanValue("Players only", this, false);
    private final BooleanValue showModifiedHitbox = new BooleanValue("Show modified hitbox", this, true);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);

    private EntityLivingBase pending;

    @EventLink
    public final Listener<MouseButtonEvent> onMouseButton = event -> {
        // MouseButtonEvent 传的是原始键号：0=左键 1=右键 2=中键（不是 LWJGL 的 100+ 编码）
        if (aEg.thePlayer == null || aEg.theWorld == null || event.cW() != 0
                || !Mouse.isButtonDown(0) || aEg.currentScreen != null || aEg.thePlayer.isBlocking()
                || this.multiplier.wo().doubleValue() <= 0.0) {
            return;
        }
        if (aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
            return;
        }
        if (this.weaponOnly.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return;
            }
        }
        EntityLivingBase target = this.pick();
        if (target == null || target instanceof EntityPlayer && FriendManager.isFriend(target.getName())
                || this.playersOnly.wo() && !(target instanceof EntityPlayer)) {
            return;
        }
        this.pending = target;
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.pending == null) {
            return;
        }
        EntityLivingBase target = this.pending;
        this.pending = null;
        if (aEg.currentScreen == null && !aEg.thePlayer.isBlocking()
                && aEg.theWorld.getEntityByID(target.getEntityId()) != null) {
            aEg.playerController.attackEntity(aEg.thePlayer, target);
        }
    };

    private EntityLivingBase pick() {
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
        List<Entity> entities = aEg.theWorld.getEntitiesWithinAABBExcludingEntity(aEg.thePlayer, scan);
        EntityLivingBase best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : entities) {
            if (!(entity instanceof EntityLivingBase) || !entity.canBeCollidedWith() || ((EntityLivingBase) (entity)).deathTime != 0) {
                continue;
            }
            float border = (float)(((EntityLivingBase) (entity)).getCollisionBorderSize() * this.multiplier.wo().doubleValue());
            AxisAlignedBB box = ((EntityLivingBase) (entity)).getEntityBoundingBox().expand(border, border, border);
            MovingObjectPosition hit = box.calculateIntercept(eyes, end);
            if (hit == null) {
                continue;
            }
            MovingObjectPosition block = aEg.theWorld.rayTraceBlocks(eyes, hit.hitVec, false, false, false);
            if (block != null && block.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
                continue;
            }
            double distance = eyes.distanceTo(hit.hitVec);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = ((EntityLivingBase) (entity));
            }
        }
        return best;
    }

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (!this.showModifiedHitbox.wo() || aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer
                    || ((EntityLivingBase) (entity)) instanceof EntityArmorStand || ((EntityLivingBase) (entity)).isInvisible() || ((EntityLivingBase) (entity)).deathTime != 0
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > 4096.0) {
                continue;
            }
            double x = ((EntityLivingBase) (entity)).lastTickPosX + (((EntityLivingBase) (entity)).posX - ((EntityLivingBase) (entity)).lastTickPosX) * event.getPartialTicks() - aEg.getRenderManager().viewerPosX;
            double y = ((EntityLivingBase) (entity)).lastTickPosY + (((EntityLivingBase) (entity)).posY - ((EntityLivingBase) (entity)).lastTickPosY) * event.getPartialTicks() - aEg.getRenderManager().viewerPosY;
            double z = ((EntityLivingBase) (entity)).lastTickPosZ + (((EntityLivingBase) (entity)).posZ - ((EntityLivingBase) (entity)).lastTickPosZ) * event.getPartialTicks() - aEg.getRenderManager().viewerPosZ;
            float border = (float)(((EntityLivingBase) (entity)).getCollisionBorderSize() * this.multiplier.wo().doubleValue());
            AxisAlignedBB bb = ((EntityLivingBase) (entity)).getEntityBoundingBox().expand(border, border, border);
            AxisAlignedBB box = new AxisAlignedBB(bb.minX - ((EntityLivingBase) (entity)).posX + x, bb.minY - ((EntityLivingBase) (entity)).posY + y, bb.minZ - ((EntityLivingBase) (entity)).posZ + z,
                    bb.maxX - ((EntityLivingBase) (entity)).posX + x, bb.maxY - ((EntityLivingBase) (entity)).posY + y, bb.maxZ - ((EntityLivingBase) (entity)).posZ + z);
            GlStateManager.pushMatrix();
            GlStateManager.disableTexture2D();
            GlStateManager.disableDepth();
            GlStateManager.enableBlend();
            RenderGlobal.drawSelectionBoundingBox(box);
            GlStateManager.enableTexture2D();
            GlStateManager.enableDepth();
            GlStateManager.disableBlend();
            GlStateManager.popMatrix();
        }
    };

    @Override
    public void onDisable() {
        this.pending = null;
    }
}