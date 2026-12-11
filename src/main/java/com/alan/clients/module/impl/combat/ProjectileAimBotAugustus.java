package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * ProjectileAimBot，移植自 Augustus：
 * 优先跟随 KillAura 的远程目标（3.3 格内不启用），按目标位移预测后用抛物线采样搜索雪球/鸡蛋落点。
 * Combat 模式可自动切投射物槽并每 10 tick 出手；AssistAtRightClick 时仅在拉弓/使用物品键且手持投射物生效。
 * Augustus 的完整 ProjectileSimulator/EntityMovementPredictor 简化为线性位移 + 固定速度/重力/阻力采样。
 */
@ModuleInfo(aliases = {"ProjectileAimBot - Augustus"}, description = "投射物弹道自瞄（移植自 Augustus）", category = Category.COMBAT)
public final class ProjectileAimBotAugustus extends Module {

    private final NumberValue maxFov = new NumberValue("Max Target Look FOV Diff", this, 180.0, 20.0, 180.0, 1.0);
    private final BooleanValue combat = new BooleanValue("Combat", this, true);
    private final BooleanValue predict = new BooleanValue("Predict", this, true);
    private final BooleanValue silentSlotSwitching = new BooleanValue("Silent Slot Switching", this, true);
    private final BooleanValue onlyAtKillAura = new BooleanValue("Only at KillAura", this, true);
    private final BooleanValue onlyKillAuraTarget = new BooleanValue("Only KillAura target", this, true);
    private final NumberValue aimRange = new NumberValue("Aim Range", this, 10.0, 3.0, 15.0, 1.0);
    private final BooleanValue assistAtRightClick = new BooleanValue("Assist at right click", this, false);
    private final BooleanValue autoThrow = new BooleanValue("Auto Throw", this, true);

    private int switchBack = -1;
    private int ticksSinceThrow;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || aEg.thePlayer.rotationPitch > 60.0F) {
            return;
        }
        this.ticksSinceThrow++;
        EntityLivingBase target = this.findTarget();
        if (target == null) {
            this.restoreSlot();
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        boolean holdingProjectile = held != null && this.isProjectile(held);
        if (aEg.gameSettings.cgI.isKeyDown() && !(this.assistAtRightClick.wo() && holdingProjectile)) {
            return;
        }
        if (!holdingProjectile && this.combat.wo() && this.silentSlotSwitching.wo()) {
            int slot = this.findProjectileSlot();
            if (slot == -1) {
                return;
            }
            if (this.switchBack == -1) {
                this.switchBack = aEg.thePlayer.inventory.currentItem;
            }
            aEg.thePlayer.inventory.currentItem = slot;
            aEg.playerController.syncCurrentPlayItem();
            held = aEg.thePlayer.getHeldItem();
            if (held == null || !this.isProjectile(held)) {
                return;
            }
        }
        Vector2f rotations = this.calculateRotation(target);
        if (rotations == null) {
            return;
        }
        RotationComponent.setRotations(rotations, 180.0F, MovementFix.NORMAL);
        if (this.autoThrow.wo() && holdingProjectile && this.ticksSinceThrow > 10) {
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            this.ticksSinceThrow = 0;
        }
    };

    private EntityLivingBase findTarget() {
        KillAura aura = this.e(KillAura.class);
        if (this.combat.wo() && aura != null && aura.isEnabled() && aura.jE != null) {
            return this.distanceToBoxSquared(aura.jE) < 3.3 * 3.3 ? null : aura.jE;
        }
        if (!aEg.gameSettings.cgI.isKeyDown() && this.combat.wo() && this.onlyAtKillAura.wo() && this.onlyKillAuraTarget.wo()) {
            return null;
        }
        double maxSq = this.aimRange.wo().doubleValue() * this.aimRange.wo().doubleValue();
        double best = maxSq;
        EntityLivingBase result = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof net.minecraft.entity.player.EntityPlayer) || ((net.minecraft.entity.player.EntityPlayer) (entity)) == aEg.thePlayer
                    || ((net.minecraft.entity.player.EntityPlayer) (entity)).isDead || Client.a.getBotManager().a(((net.minecraft.entity.player.EntityPlayer) (entity)))) {
                continue;
            }
            double distance = this.distanceToBoxSquared(((net.minecraft.entity.player.EntityPlayer) (entity)));
            if (distance >= 3.2 * 3.2 && distance < best && this.inFov(((net.minecraft.entity.player.EntityPlayer) (entity)))) {
                best = distance;
                result = ((net.minecraft.entity.player.EntityPlayer) (entity));
            }
        }
        return result;
    }

    private boolean inFov(EntityLivingBase target) {
        double dx = target.posX - aEg.thePlayer.posX;
        double dz = target.posZ - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        return Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.maxFov.wo().floatValue();
    }

    private Vector2f calculateRotation(EntityLivingBase target) {
        double eyeX = aEg.thePlayer.posX;
        double eyeY = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double eyeZ = aEg.thePlayer.posZ;
        double dx = target.posX - eyeX;
        double dz = target.posZ - eyeZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        int flightTicks = Math.max(1, (int)Math.round(horizontal / 1.5));
        double targetX = target.posX;
        double targetY = target.posY + target.height * 0.5;
        double targetZ = target.posZ;
        if (this.predict.wo()) {
            targetX += (target.posX - target.lastTickPosX) * flightTicks;
            targetY += (target.posY - target.lastTickPosY) * flightTicks;
            targetZ += (target.posZ - target.lastTickPosZ) * flightTicks;
        }
        dx = targetX - eyeX;
        double dy = targetY - eyeY;
        dz = targetZ - eyeZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        double yawRad = Math.toRadians(yaw);
        double dirX = -Math.sin(yawRad);
        double dirZ = Math.cos(yawRad);
        float bestPitch = Float.NaN;
        double bestDistance = Double.MAX_VALUE;
        for (int pitch = -80; pitch <= 80; pitch += 2) {
            double pitchRad = Math.toRadians(pitch);
            double vx = dirX * Math.cos(pitchRad) * 1.5;
            double vy = -Math.sin(pitchRad) * 1.5;
            double vz = dirZ * Math.cos(pitchRad) * 1.5;
            double x = eyeX;
            double y = eyeY;
            double z = eyeZ;
            for (int tick = 0; tick < 80; tick++) {
                x += vx;
                y += vy;
                z += vz;
                vy -= 0.03;
                vx *= 0.99;
                vy *= 0.99;
                vz *= 0.99;
                double ex = x - targetX;
                double ey = y - targetY;
                double ez = z - targetZ;
                double distance = ex * ex + ey * ey + ez * ez;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestPitch = pitch;
                }
            }
        }
        return Float.isNaN(bestPitch) ? null : new Vector2f(yaw, bestPitch);
    }

    private boolean isProjectile(ItemStack stack) {
        return stack.getItem() == Items.snowball || stack.getItem() == Items.egg;
    }

    private int findProjectileSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && this.isProjectile(stack)) {
                return i;
            }
        }
        return -1;
    }

    private double distanceToBoxSquared(EntityLivingBase entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
        double dx = Math.max(Math.max(box.minX - aEg.thePlayer.posX, aEg.thePlayer.posX - box.maxX), 0.0);
        double dy = Math.max(Math.max(box.minY - aEg.thePlayer.posY, aEg.thePlayer.posY - box.maxY), 0.0);
        double dz = Math.max(Math.max(box.minZ - aEg.thePlayer.posZ, aEg.thePlayer.posZ - box.maxZ), 0.0);
        return dx * dx + dy * dy + dz * dz;
    }

    private void restoreSlot() {
        if (aEg.thePlayer != null && this.switchBack != -1 && aEg.thePlayer.inventory.currentItem != this.switchBack) {
            aEg.thePlayer.inventory.currentItem = this.switchBack;
            aEg.playerController.syncCurrentPlayItem();
        }
        this.switchBack = -1;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.restoreSlot();

    @Override
    public void onEnable() {
        this.ticksSinceThrow = 0;
    }

    @Override
    public void onDisable() {
        this.restoreSlot();
    }
}