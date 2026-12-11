package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostStrafeEvent;
import com.alan.clients.newevent.impl.motion.StrafeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * FastAccel，移植自 Slinky（src/logic/move/fast_accel.cpp）。
 * 原版要从静止加速好几 tick 才到全速。这里先算出当前按键的稳态速度
 * （速度每 tick 乘 0.546 再加一次推力，20 tick 后收敛），再按 acceleration 插值。
 *
 * 钩子对齐：Slinky 挂的是 move_flying（施加输入之前），对应本工程的 StrafeEvent；
 * 速度改写放在 PostStrafeEvent（motion 已叠加输入之后），只缩放水平速度、不改方向。
 * 挂在 PreUpdate 不行：那时 movementInput 还是上一 tick 的值，motion 也尚未更新。
 */
@ModuleInfo(aliases = {"FastAccel - Slinky"}, description = "地面快速加速到全速（移植自 Slinky）", category = Category.MOVEMENT)
public final class FastAccelSlinky extends Module {

    private static final double GROUND_FRICTION = 0.546;

    private final NumberValue acceleration = new NumberValue("Acceleration", this, 1.0, 0.0, 1.0, 0.05);
    private final BooleanValue requireWeapon = new BooleanValue("Require Weapon", this, false);
    private final BooleanValue requireNotDamaged = new BooleanValue("Require Not Damaged", this, true);

    // 本 tick 的稳态速度；NaN 表示本 tick 不参与
    private double topSpeed = Double.NaN;

    @EventLink
    public final Listener<StrafeEvent> onStrafe = event -> {
        this.topSpeed = Double.NaN;
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (event.getForward() == 0.0F && event.getStrafe() == 0.0F) {
            return;
        }
        if (this.requireWeapon.wo() && !this.holdingWeapon()) {
            return;
        }
        if (this.requireNotDamaged.wo() && aEg.thePlayer.hurtTime > 0) {
            return;
        }
        if (!aEg.thePlayer.onGround) {
            return;
        }
        // moveFlying 会把输入归一化后乘 friction，推力随输入方向变化
        float inputLength = (float) Math.hypot(event.getStrafe(), event.getForward());
        double push = event.getFriction() * Math.min(1.0F, inputLength);
        double top = push;
        for (int tick = 0; tick < 19; tick++) {
            top = top * GROUND_FRICTION + push;
        }
        if (aEg.thePlayer.isSprinting()) {
            top += 0.2;
        }
        this.topSpeed = top;
    };

    @EventLink
    public final Listener<PostStrafeEvent> onPostStrafe = event -> {
        if (Double.isNaN(this.topSpeed) || aEg.thePlayer == null) {
            return;
        }
        double top = this.topSpeed;
        this.topSpeed = Double.NaN;
        double current = Math.hypot(aEg.thePlayer.motionX, aEg.thePlayer.motionZ);
        // 极小速度下按比例缩放会把结果放大成天文数字，阈值内直接跳过
        if (current < 1.0E-4 || current >= top) {
            return;
        }
        double newSpeed = current + (top - current) * this.acceleration.wo().doubleValue();
        aEg.thePlayer.motionX = aEg.thePlayer.motionX / current * newSpeed;
        aEg.thePlayer.motionZ = aEg.thePlayer.motionZ / current * newSpeed;
    };

    @Override
    public void onDisable() {
        this.topSpeed = Double.NaN;
    }

    // 与 Slinky 的 weapons_check 一致：剑/斧算武器
    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof net.minecraft.item.ItemSword
                || held.getItem() instanceof net.minecraft.item.ItemAxe);
    }
}