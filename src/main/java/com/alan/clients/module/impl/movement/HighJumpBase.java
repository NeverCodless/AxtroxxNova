package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.JumpEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;

/**
 * HighJump 公用底座：通过 JumpEvent 改写起跳初速度。
 * Vanilla = 原版初速度 × 倍率；Custom = 直接指定初速度。
 * 只会作用于本地玩家（事件只在 EntityPlayerSP 上派发）。
 */
public abstract class HighJumpBase extends Module {

    protected ModeValue mode;
    protected NumberValue multiplier;
    protected NumberValue motion;
    protected BooleanValue onlyMoving;

    protected HighJumpBase(String defaultMode, double multiplierDefault, double motionDefault, boolean onlyMovingDefault) {
        this.mode = new ModeValue("Mode", this)
                .add(new SubMode("Vanilla")).add(new SubMode("Custom"))
                .setDefault(defaultMode);
        this.multiplier = new NumberValue("Multiplier", this, multiplierDefault, 1.0, 4.0, 0.05);
        this.motion = new NumberValue("Motion", this, motionDefault, 0.1, 2.0, 0.05);
        this.onlyMoving = new BooleanValue("Only Moving", this, onlyMovingDefault);
    }

    @EventLink
    public final Listener<JumpEvent> onJump = event -> {
        if (this.onlyMoving.wo() && !MoveUtil.isMoving()) {
            return;
        }
        if ("Vanilla".equals(this.mode.wo().getName())) {
            event.setJumpMotion(event.getJumpMotion() * this.multiplier.wo().floatValue());
        } else {
            event.setJumpMotion(this.motion.wo().floatValue());
        }
    };
}
