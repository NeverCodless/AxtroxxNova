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
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.opengl.Display;

/**
 * AimAssist，移植自 RavenB4：
 * 按「与准星的最小 yaw 夹角」选目标（不是最近距离），用 0.3+14.7*s² 的非线性速率逼近；
 * 可分别旋转 yaw/pitch、 Silent aim 走 RotationComponent、点击/武器/隐形/怪物/队伍/机器人过滤。
 * GCD 灵敏度对齐保留，避免小角度转动被服务端量化。
 */
@ModuleInfo(aliases = {"AimAssist - RavenB4"}, description = "角度优先瞄准（移植自 RavenB4）", category = Category.COMBAT)
public final class AimAssistRavenB4 extends Module {

    private final NumberValue speed = new NumberValue("Speed", this, 50.0, 1.0, 100.0, 1.0);
    private final NumberValue fov = new NumberValue("FOV", this, 90.0, 1.0, 360.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 4.5, 1.0, 8.0, 0.1);
    private final BooleanValue rotateYaw = new BooleanValue("Rotate yaw", this, true);
    private final BooleanValue rotatePitch = new BooleanValue("Rotate pitch", this, true);
    private final BooleanValue aimInvis = new BooleanValue("Aim invis", this, false);
    private final BooleanValue aimMobs = new BooleanValue("Aim mobs", this, false);
    private final BooleanValue aimThroughBlocks = new BooleanValue("Aim through blocks", this, false);
    private final BooleanValue clickAim = new BooleanValue("Click aim", this, true);
    private final BooleanValue ignoreTeammates = new BooleanValue("Ignore teammates", this, true);
    private final BooleanValue silentAim = new BooleanValue("Silent aim", this, false);
    private final BooleanValue stopOnTarget = new BooleanValue("Stop on target", this, false);
    private final BooleanValue stopWhenBreaking = new BooleanValue("Stop when breaking", this, false);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null || !Display.isActive()) {
            return;
        }
        if (this.weaponOnly.wo() && !this.holdingWeapon()) {
            return;
        }
        if (this.clickAim.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            return;
        }
        if (this.stopWhenBreaking.wo() && aEg.thePlayer.capabilities.allowEdit && aEg.gameSettings.cgK.isKeyDown()
                && aEg.objectMouseOver != null && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        EntityLivingBase target = this.findTarget();
        if (target == null || this.stopOnTarget.wo() && aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit == target) {
            return;
        }
        float baseYaw = aEg.thePlayer.pl;
        float basePitch = aEg.thePlayer.rotationPitch;
        float[] to = this.rotationsToBox(target);
        float yaw = baseYaw;
        float pitch = basePitch;
        if (this.speed.wo().doubleValue() >= 100.0) {
            yaw = to[0];
            pitch = to[1];
        } else {
            float dyaw = MathHelper.wrapAngleTo180_float(to[0] - baseYaw);
            float dpitch = to[1] - basePitch;
            double s = this.speed.wo().doubleValue() / 100.0;
            double rate = 0.3 + 14.7 * s * s;
            double ay = Math.abs(dyaw);
            double ap = Math.abs(dpitch);
            double near = Math.min(1.0, ay / Math.max(10.0, this.fov.wo().doubleValue()));
            double step = rate * (0.3 + (5 + ThreadLocalRandom.current().nextInt(3)) * near);
            double k = Math.max(1.0, Math.max(ay / Math.max(1.0E-6, step), ap / Math.max(1.0E-6, step)));
            yaw = baseYaw + (float)Math.copySign(Math.min(ay, ay / k), dyaw);
            pitch = MathHelper.clamp_float(basePitch + (float)Math.copySign(Math.min(ap, ap / k), dpitch), -90.0F, 90.0F);
        }
        float sensitivity = aEg.gameSettings.mouseSensitivity * 0.6F + 0.2F;
        float gcd = sensitivity * sensitivity * sensitivity * 1.2F;
        yaw -= yaw % gcd;
        pitch -= pitch % gcd;
        if (this.silentAim.wo()) {
            if (this.rotateYaw.wo() || this.rotatePitch.wo()) {
                RotationComponent.setRotations(new Vector2f(yaw, pitch), 180.0F, MovementFix.NORMAL);
            }
            return;
        }
        if (this.rotateYaw.wo()) {
            aEg.thePlayer.pl = yaw;
        }
        if (this.rotatePitch.wo()) {
            aEg.thePlayer.rotationPitch = pitch;
        }
    };

    private EntityLivingBase findTarget() {
        double halfFov = this.fov.wo().doubleValue() / 2.0;
        double maxSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        double bestAngle = Double.MAX_VALUE;
        EntityLivingBase found = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).deathTime != 0
                    || aEg.thePlayer.getDistanceSqToEntity(((EntityLivingBase) (entity))) > maxSq) {
                continue;
            }
            if (!this.aimInvis.wo() && ((EntityLivingBase) (entity)).isInvisible()) {
                continue;
            }
            if (Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            double dx = ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX;
            double dz = ((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ;
            float yawTo = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
            double angle = Math.abs(MathHelper.wrapAngleTo180_float(yawTo - aEg.thePlayer.pl));
            if (angle > halfFov || angle >= bestAngle) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName())
                        || this.ignoreTeammates.wo() && TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (!this.aimMobs.wo() || !(((EntityLivingBase) (entity)) instanceof EntityMob)) {
                continue;
            }
            if (!this.aimThroughBlocks.wo() && !aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
                continue;
            }
            bestAngle = angle;
            found = ((EntityLivingBase) (entity));
        }
        return found;
    }

    private float[] rotationsToBox(EntityLivingBase target) {
        AxisAlignedBB box = target.getEntityBoundingBox();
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
        return new float[]{
                (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F,
                (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))
        };
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }
}