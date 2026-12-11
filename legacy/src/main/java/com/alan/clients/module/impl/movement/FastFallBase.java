package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;

/**
 * FastFall 公用底座：下落段加快竖直速度。
 * Multiply = motionY 乘系数（保留原有下落节奏）；Set = 固定下落速度（手感更硬）。
 * 跳过水面 / 岩浆 / 飞行 / 骑乘，防止把正常载具或游泳速度打断。
 */
public abstract class FastFallBase extends Module {

    protected ModeValue mode;
    protected NumberValue value;
    protected BooleanValue onlySneaking;

    protected FastFallBase(String defaultMode, double valueDefault, boolean onlySneakingDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Multiply")).add(new SubMode("Set"))
                .setDefault(defaultMode);
        this.value = new NumberValue("Value", this, valueDefault, 0.1, 5.0, 0.05);
        this.onlySneaking = new BooleanValue("Only Sneaking", this, onlySneakingDefault);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer.onGround || aEg.thePlayer.motionY >= 0.0
                || aEg.thePlayer.isInWater() || aEg.thePlayer.isInLava()
                || aEg.thePlayer.capabilities.isFlying || aEg.thePlayer.isRiding()) {
            return;
        }
        if (this.onlySneaking.wo() && !aEg.gameSettings.keyBindSneak.isKeyDown()) {
            return;
        }
        if ("Multiply".equals(this.mode.wo().getName())) {
            // 指数叠加必须夹住下限，否则连续下落几秒就会变成瞬移
            aEg.thePlayer.motionY = Math.max(aEg.thePlayer.motionY * this.value.wo().doubleValue(), -3.0);
        } else {
            aEg.thePlayer.motionY = -this.value.wo().doubleValue();
        }
    };
}
