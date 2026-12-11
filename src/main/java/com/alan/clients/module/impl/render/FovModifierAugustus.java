package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * FovModifier，移植自 Augustus：
 * 支持 Default/Sprint/Speed 三种 FOV，启用 IgnoreDynamicFov 覆盖 vanilla 自带的 sprint 收紧效果。
 */
@ModuleInfo(aliases = {"FovModifier - Augustus"}, description = "动态 FOV 控制器（移植自 Augustus）", category = Category.RENDER)
public final class FovModifierAugustus extends Module {

    private final NumberValue defaultFov = new NumberValue("Default FOV", this, 85.0, 30.0, 150.0, 0.5);
    private final NumberValue sprintFov = new NumberValue("Sprint FOV", this, 90.0, 30.0, 150.0, 0.5);
    private final NumberValue speedFov = new NumberValue("Speed FOV", this, 100.0, 30.0, 150.0, 0.5);
    private final BooleanValue ignoreDynamicFov = new BooleanValue("Ignore Dynamic", this, true);
    // 缓动过渡时长（毫秒）：对齐参考 AnimationTime，0 = 瞬切
    private final NumberValue animationTime = new NumberValue("Animation Time (ms)", this, 0.0, 0.0, 1000.0, 10.0);
    private float previousFov = -1.0F;
    private float currentFov = -1.0F;
    private float targetFov = -1.0F;
    private float transitionStart = -1.0F;
    private long transitionAt;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.gameSettings == null || aEg.thePlayer == null) {
            return;
        }
        long now = System.currentTimeMillis();
        float target = this.defaultFov.wo().floatValue();
        if (this.isSpeedActive()) {
            target = this.speedFov.wo().floatValue();
        } else if (aEg.thePlayer.isSprinting()) {
            target = this.sprintFov.wo().floatValue();
        }
        if (!this.ignoreDynamicFov.wo()) {
            return;
        }
        float duration = this.animationTime.wo().floatValue();
        if (duration <= 0.0F) {
            aEg.gameSettings.fovSetting = target;
            this.currentFov = target;
            this.targetFov = target;
            return;
        }
        if (this.currentFov < 0.0F) {
            this.currentFov = aEg.gameSettings.fovSetting;
        }
        if (this.targetFov != target) {
            this.targetFov = target;
            // 记录过渡起点，用 Animation Time 线性插值（参考为缓动曲线，此处线性、观感接近）
            this.transitionStart = this.currentFov;
            this.transitionAt = now;
        }
        float elapsed = (now - this.transitionAt) / duration;
        if (elapsed >= 1.0F) {
            this.currentFov = target;
        } else {
            this.currentFov = this.transitionStart + (target - this.transitionStart) * elapsed;
        }
        aEg.gameSettings.fovSetting = this.currentFov;
    };

    private boolean isSpeedActive() {
        return aEg.thePlayer.onGround
                && aEg.thePlayer.motionX * aEg.thePlayer.motionX + aEg.thePlayer.motionZ * aEg.thePlayer.motionZ > 0.08
                && !aEg.thePlayer.isSprinting();
    }

    @Override
    public void onEnable() {
        if (aEg.gameSettings != null) {
            this.previousFov = aEg.gameSettings.fovSetting;
        }
        this.currentFov = -1.0F;
        this.targetFov = -1.0F;
        this.transitionStart = -1.0F;
        this.transitionAt = 0L;
    }

    @Override
    public void onDisable() {
        if (aEg.gameSettings != null && this.previousFov >= 0.0F) {
            aEg.gameSettings.fovSetting = this.previousFov;
        }
    }
}
