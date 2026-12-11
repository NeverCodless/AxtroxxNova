package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.motion.SafeWalkEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * FastStop，移植自 Augustus：
 * 松开移动键的瞬间立刻停住（而不是靠摩擦减速滑行），用于近战拉身位/取消惯性。
 * 分地面/空中两套模式：None 不处理；Unlegit 把水平 motion 直接清零（暴力、可能被反作弊记录）；
 * UnlegitEdge 只在“刚停下且仍带惯性”时临时开启 SafeWalk，防止顺势掉下边缘。
 * Legit 用简化运动学预测近似原版的逐 tick 位置预演：记录停止瞬间惯性，枚举 3x3 输入，
 * 以摩擦 0.91 估算 8 tick 后落点，选最接近原点的抵消输入（见 predict）。
 */
@ModuleInfo(aliases = {"FastStop - Augustus"}, description = "松开移动键立即停住（移植自 Augustus）", category = Category.MOVEMENT)
public final class FastStopAugustus extends Module {

    private final ModeValue onGroundMode = new ModeValue("OnGround Mode", this)
        .add(new SubMode("None"))
        .add(new SubMode("Legit"))
        .add(new SubMode("Unlegit"))
        .add(new SubMode("Unlegit Edge"))
        .setDefault("Unlegit");
    private final ModeValue inAirMode = new ModeValue("InAir Mode", this)
        .add(new SubMode("None"))
        .add(new SubMode("Legit"))
        .add(new SubMode("Unlegit"))
        .add(new SubMode("Unlegit Edge"))
        .setDefault("Unlegit");
    private final BooleanValue notWhileFlying = new BooleanValue("Not While Flying", this, false);

    private boolean isMovingInput;
    private boolean wasMovingInput;
    private boolean edgeSafeWalk;
    private boolean stopCompleted;
    private double initialMotionX;
    private double initialMotionZ;
    private double stopOriginX;
    private double stopOriginZ;

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        this.wasMovingInput = this.isMovingInput;
        this.isMovingInput = event.getForward() != 0.0F || event.getStrafe() != 0.0F;
        if (aEg.thePlayer == null) {
            return;
        }
        ModeValue mode = aEg.thePlayer.onGround ? this.onGroundMode : this.inAirMode;
        if (!mode.wo().getName().equals("Legit")) {
            return;
        }
        if (this.justStoppedMoving()) {
            // 记录停止瞬间的惯性方向与位置，随后用输入反推抵消
            this.initialMotionX = aEg.thePlayer.motionX;
            this.initialMotionZ = aEg.thePlayer.motionZ;
            this.stopOriginX = aEg.thePlayer.posX;
            this.stopOriginZ = aEg.thePlayer.posZ;
            this.stopCompleted = false;
        }
        if (this.stopCompleted || this.initialMotionX == 0.0 && this.initialMotionZ == 0.0) {
            return;
        }
        // 枚举 3x3 输入组合，用简化摩擦模型预测落点，选最接近停止原点的组合
        double bestDistance = Double.MAX_VALUE;
        float bestForward = 0.0F;
        float bestStrafe = 0.0F;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                double[] predicted = this.predict(i, j);
                double dx = predicted[0] - this.stopOriginX;
                double dz = predicted[1] - this.stopOriginZ;
                double distance = dx * dx + dz * dz;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bestForward = i;
                    bestStrafe = j;
                }
            }
        }
        // 预测落点与原点的方向相反说明已经越过，直接结束
        double predictedDx = this.predict(bestForward, bestStrafe)[0] - this.stopOriginX;
        double predictedDz = this.predict(bestForward, bestStrafe)[1] - this.stopOriginZ;
        if (!this.hasSameSign(predictedDx, this.initialMotionX)
                || !this.hasSameSign(predictedDz, this.initialMotionZ)) {
            this.stopCompleted = true;
            return;
        }
        event.setForward(bestForward);
        event.setStrafe(bestStrafe);
    };

    /**
     * 简化运动学预测：以当前速度 + 输入方向加速，落地摩擦 0.91 衰减，估算 8 tick 后的水平位置。
     * Nova 无参考实现所用的完整物理预测器，这里用足够接近的近似来选取抵消输入。
     */
    private double[] predict(float forward, float strafe) {
        double yaw = Math.toRadians(aEg.thePlayer.pl);
        double motionX = this.initialMotionX;
        double motionZ = this.initialMotionZ;
        double x = aEg.thePlayer.posX;
        double z = aEg.thePlayer.posZ;
        double speed = Math.sqrt(motionX * motionX + motionZ * motionZ);
        double strafeX = Math.cos(yaw) * strafe - Math.sin(yaw) * forward;
        double strafeZ = Math.sin(yaw) * strafe + Math.cos(yaw) * forward;
        if (speed > 0.0) {
            double factor = Math.min(1.0, speed / 0.1);
            motionX += strafeX * 0.026 * factor;
            motionZ += strafeZ * 0.026 * factor;
        }
        for (int tick = 0; tick < 8; tick++) {
            x += motionX;
            z += motionZ;
            motionX *= 0.91;
            motionZ *= 0.91;
        }
        return new double[]{x, z};
    }

    private boolean hasSameSign(double a, double b) {
        if (Double.isNaN(a) || Double.isNaN(b)) {
            return false;
        }
        return a != 0.0 && b != 0.0 ? a > 0.0 == b > 0.0 : a == 0.0 && b == 0.0;
    }

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.notWhileFlying.wo() && aEg.thePlayer.capabilities.isFlying) {
            return;
        }
        ModeValue mode = aEg.thePlayer.onGround ? this.onGroundMode : this.inAirMode;
        if (!mode.wo().getName().equals("Unlegit")) {
            return;
        }
        if (this.justStoppedMoving() && this.hasHorizontalMotion()
                && !aEg.thePlayer.isInWater() && !aEg.thePlayer.isInLava()) {
            aEg.thePlayer.motionX = 0.0;
            aEg.thePlayer.motionZ = 0.0;
        }
    };

    @EventLink
    public final Listener<SafeWalkEvent> onSafeWalk = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.notWhileFlying.wo() && aEg.thePlayer.capabilities.isFlying) {
            return;
        }
        ModeValue mode = aEg.thePlayer.onGround ? this.onGroundMode : this.inAirMode;
        if (!mode.wo().getName().equals("Unlegit Edge")) {
            return;
        }
        if (this.hasHorizontalMotion()) {
            if (this.justStoppedMoving()) {
                this.edgeSafeWalk = true;
            }
            if (this.edgeSafeWalk) {
                // SafeWalk 事件用负距离表示“强制开启”
                event.h(-5.0);
            }
        } else {
            this.edgeSafeWalk = false;
        }
    };

    private boolean justStoppedMoving() {
        return !this.isMovingInput && this.wasMovingInput;
    }

    private boolean hasHorizontalMotion() {
        return aEg.thePlayer.motionX != 0.0 || aEg.thePlayer.motionZ != 0.0;
    }

    @Override
    public void onDisable() {
        this.stopCompleted = true;
        this.initialMotionX = 0.0;
        this.initialMotionZ = 0.0;
        this.isMovingInput = false;
        this.wasMovingInput = false;
        this.edgeSafeWalk = false;
    }
}
