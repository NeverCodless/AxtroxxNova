package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.RayCastUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;

/**
 * AimAssist，移植自 LeaderClient：
 * 按住攻击键（或松手 350ms 内）给范围内、视野内、未锁定的最近玩家一个很小的视角增量，
 * 横向/纵向速度分开，按 Smoothing 在目标包围盒最近点与中心之间插值。
 * 优先把候选缩到攻击距离内；支持武器限定、工具、挖方块时禁用、好友/队伍/机器人过滤。
 * 与 ghost 分类的 Rise 版 AimAssist（Legit/Blatant + RotationComponent）行为不同。
 */
@ModuleInfo(aliases = {"AimAssist - LeaderClient"}, description = "低幅度攻击瞄准（移植自 LeaderClient）", category = Category.COMBAT)
public final class AimAssistLeaderClient extends Module {

    private final NumberValue horizontalSpeed = new NumberValue("Horizontal Speed", this, 3.0, 0.0, 10.0, 0.1);
    private final NumberValue verticalSpeed = new NumberValue("Vertical Speed", this, 0.0, 0.0, 10.0, 0.1);
    private final NumberValue smoothing = new NumberValue("Smoothing", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 4.5, 3.0, 8.0, 0.1);
    private final NumberValue fov = new NumberValue("FOV", this, 90.0, 30.0, 360.0, 1.0);
    private final BooleanValue weaponOnly = new BooleanValue("Weapons Only", this, true);
    private final BooleanValue allowTools = new BooleanValue("Allow Tools", this, false);
    private final BooleanValue breakingBlocks = new BooleanValue("Breaking Blocks", this, false);
    private final BooleanValue botChecks = new BooleanValue("Bot Check", this, true);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);

    private boolean wasAttacking;
    private long lastAttackPress;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        boolean attacking = aEg.gameSettings.cgK.isKeyDown();
        if (attacking && !this.wasAttacking) {
            this.lastAttackPress = System.currentTimeMillis();
        }
        this.wasAttacking = attacking;
        if (!this.weaponOnly.wo() || this.isAllowedHeldItem()) {
            boolean lookingAtBlock = this.breakingBlocks.wo() && aEg.objectMouseOver != null
                    && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK;
            if (attacking || !lookingAtBlock) {
                if (attacking || System.currentTimeMillis() - this.lastAttackPress >= 350L) {
                    EntityPlayer target = this.selectTarget();
                    if (target != null) {
                        this.aimAt(target);
                    }
                }
            }
        }
    };

    private boolean isAllowedHeldItem() {
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || held.getItem() == null) {
            return false;
        }
        return held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe
                || this.allowTools.wo() && held.getItem() instanceof ItemTool;
    }

    private EntityPlayer selectTarget() {
        if (aEg.theWorld.playerEntities.size() <= 1) {
            return null;
        }
        double max = this.range.wo().doubleValue();
        double maxSq = max * max;
        // 每 tick 只做一次准星射线，避免对每个候选重复 raycast
        MovingObjectPosition crosshair = RayCastUtil.c(new Vector2f(aEg.thePlayer.pl, aEg.thePlayer.rotationPitch), max);
        EntityPlayer bestReach = null;
        double bestReachSq = 9.0;
        EntityPlayer bestAny = null;
        double bestAnySq = maxSq;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player == aEg.thePlayer.ridingEntity || player.deathTime > 0
                    || FriendManager.isFriend(player.getName())
                    || this.teams.wo() && TeamsExhibition.isSameTeam(player)
                    || this.botChecks.wo() && Client.a.getBotManager().a(player)) {
                continue;
            }
            double distanceSq = this.distanceToBoxSquared(player);
            if (distanceSq > maxSq) {
                continue;
            }
            AxisAlignedBB box = player.getEntityBoundingBox();
            double yawTo = Math.toDegrees(Math.atan2(box.minZ + (box.maxZ - box.minZ) * 0.5 - aEg.thePlayer.posZ,
                    box.minX + (box.maxX - box.minX) * 0.5 - aEg.thePlayer.posX)) - 90.0;
            if (Math.abs(MathHelper.wrapAngleTo180_float((float)yawTo - aEg.thePlayer.pl)) > this.fov.wo().floatValue()) {
                continue;
            }
            if (crosshair != null && crosshair.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                    && crosshair.entityHit == player) {
                continue;
            }
            if (distanceSq <= 9.0 && distanceSq < bestReachSq) {
                bestReachSq = distanceSq;
                bestReach = player;
            }
            if (distanceSq < bestAnySq) {
                bestAnySq = distanceSq;
                bestAny = player;
            }
        }
        return bestReach != null ? bestReach : bestAny;
    }

    private double distanceToBoxSquared(EntityPlayer player) {
        AxisAlignedBB box = player.getEntityBoundingBox().expand(player.getCollisionBorderSize(), player.getCollisionBorderSize(), player.getCollisionBorderSize());
        double dx = Math.max(Math.max(box.minX - aEg.thePlayer.posX, aEg.thePlayer.posX - box.maxX), 0.0);
        double dy = Math.max(Math.max(box.minY - aEg.thePlayer.posY, aEg.thePlayer.posY - box.maxY), 0.0);
        double dz = Math.max(Math.max(box.minZ - aEg.thePlayer.posZ, aEg.thePlayer.posZ - box.maxZ), 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    private void aimAt(EntityPlayer target) {
        AxisAlignedBB box = target.getEntityBoundingBox().expand(target.getCollisionBorderSize(), target.getCollisionBorderSize(), target.getCollisionBorderSize());
        double eyeY = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double closestX = MathHelper.clamp_double(aEg.thePlayer.posX, box.minX, box.maxX);
        double closestY = MathHelper.clamp_double(eyeY, box.minY, box.maxY);
        double closestZ = MathHelper.clamp_double(aEg.thePlayer.posZ, box.minZ, box.maxZ);
        double centerX = (box.minX + box.maxX) * 0.5;
        double centerY = (box.minY + box.maxY) * 0.5;
        double centerZ = (box.minZ + box.maxZ) * 0.5;
        double smooth = this.smoothing.wo().doubleValue() / 100.0;
        double dx = closestX + (centerX - closestX) * smooth - aEg.thePlayer.posX;
        double dy = closestY + (centerY - closestY) * smooth - eyeY;
        double dz = closestZ + (centerZ - closestZ) * smooth - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        float yawDelta = MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl);
        float pitchDelta = pitch - aEg.thePlayer.rotationPitch;
        aEg.thePlayer.pl += yawDelta * 0.1F * this.horizontalSpeed.wo().floatValue();
        aEg.thePlayer.rotationPitch += pitchDelta * 0.1F * this.verticalSpeed.wo().floatValue();
    }

    @Override
    public void onDisable() {
        this.wasAttacking = false;
    }
}