package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;

/**
 * KBDisplacement，移植自 Augustus：
 * 疾跑且有目标时，把攻击视角偏到 Constant 的随机 80–100°，或 Dynamic 模拟击退落点后选坠落分最高的方向，
 * 下一 tick 还原视角；ForceAttack 会在偏转后补一次攻击。
 * Dynamic 的完整 KnockbackTrajectoryUtil 模拟简化为水平速度+摩擦+落点高度采样；热键方向组/指南针 HUD 未复刻。
 */
@ModuleInfo(aliases = {"KBDisplacement - Augustus"}, description = "偏转击退方向（移植自 Augustus）", category = Category.COMBAT)
public final class KBDisplacementAugustus extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Constant")).add(new SubMode("Dynamic")).setDefault("Constant");
    private final NumberValue pitchOffset = new NumberValue("Pitch Offset", this, 0.0, -5.0, 5.0, 1.0);
    private final NumberValue minFallDistance = new NumberValue("Min Fall Distance", this, 20.0, 0.0, 100.0, 1.0);
    private final NumberValue candidates = new NumberValue("Candidates", this, 16.0, 4.0, 36.0, 1.0);
    private final BooleanValue forceAttack = new BooleanValue("Force Attack", this, true);
    private final BooleanValue onlyAtKillAuraTarget = new BooleanValue("Only at KillAura target", this, false);
    private final NumberValue maxHurtTime = new NumberValue("Max Hurt Time", this, 0.0, 0.0, 4.0, 1.0);

    private boolean displacing;
    private boolean pendingForceAttack;
    private float savedYaw;
    private float savedPitch;
    private long lastTargetScan;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.displacing) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
            this.displacing = false;
        }
        if (this.pendingForceAttack) {
            this.pendingForceAttack = false;
            if (this.forceAttack.wo() && aEg.objectMouseOver != null
                    && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                    && aEg.objectMouseOver.entityHit instanceof EntityLivingBase) {
                aEg.playerController.attackEntity(aEg.thePlayer, ((EntityLivingBase) (aEg.objectMouseOver.entityHit)));
            }
        }
        if (!aEg.thePlayer.isSprinting()) {
            return;
        }
        EntityLivingBase target = this.findTarget();
        if (target == null || target.hurtTime > this.maxHurtTime.wo().intValue()) {
            return;
        }
        float yaw = this.computeYaw(target);
        if (Float.isNaN(yaw)) {
            return;
        }
        this.savedYaw = aEg.thePlayer.pl;
        this.savedPitch = aEg.thePlayer.rotationPitch;
        float offset = ThreadLocalRandom.current().nextFloat() * 10.0F - 5.0F;
        aEg.thePlayer.pl = MathHelper.wrapAngleTo180_float(yaw);
        aEg.thePlayer.rotationPitch = MathHelper.clamp_float(this.savedPitch + this.pitchOffset.wo().floatValue() + offset, -90.0F, 90.0F);
        this.displacing = true;
        this.pendingForceAttack = true;
    };

    private EntityLivingBase findTarget() {
        if (this.onlyAtKillAuraTarget.wo()) {
            KillAura aura = this.e(KillAura.class);
            return aura != null && aura.isEnabled() ? aura.jE : null;
        }
        if (System.currentTimeMillis() - this.lastTargetScan < 250L) {
            return null;
        }
        this.lastTargetScan = System.currentTimeMillis();
        if (aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit instanceof EntityLivingBase
                && aEg.thePlayer.getDistanceToEntity(((EntityLivingBase) (aEg.objectMouseOver.entityHit))) <= 4.0) {
            return ((EntityLivingBase) (aEg.objectMouseOver.entityHit));
        }
        return null;
    }

    private float computeYaw(EntityLivingBase target) {
        if ("Constant".equals(this.mode.wo().getName())) {
            return aEg.thePlayer.pl + 80.0F + ThreadLocalRandom.current().nextFloat() * 20.0F;
        }
        int count = this.candidates.wo().intValue();
        float step = 360.0F / count;
        float bestYaw = Float.NaN;
        double bestDrop = 0.0;
        int horizon = this.minFallDistance.wo().intValue();
        for (int i = 0; i < count; i++) {
            float yaw = i * step;
            double radians = Math.toRadians(yaw);
            double vx = -Math.sin(radians) * (aEg.thePlayer.isSprinting() ? 0.75 : 0.4);
            double vz = Math.cos(radians) * (aEg.thePlayer.isSprinting() ? 0.75 : 0.4);
            double x = target.posX;
            double z = target.posZ;
            for (int tick = 0; tick < horizon; tick++) {
                x += vx;
                z += vz;
                vx *= 0.91;
                vz *= 0.91;
            }
            BlockPos pos = new BlockPos(x, target.posY - 1, z);
            int y = pos.getY();
            while (y > 0 && aEg.theWorld.isAirBlock(new BlockPos(pos.getX(), y - 1, pos.getZ()))) {
                y--;
            }
            double drop = target.posY - y;
            if (drop > bestDrop) {
                bestDrop = drop;
                bestYaw = yaw;
            }
        }
        return bestYaw;
    }

    @Override
    public void onDisable() {
        if (this.displacing && aEg.thePlayer != null) {
            aEg.thePlayer.pl = this.savedYaw;
            aEg.thePlayer.rotationPitch = this.savedPitch;
        }
        this.displacing = false;
        this.pendingForceAttack = false;
    }
}