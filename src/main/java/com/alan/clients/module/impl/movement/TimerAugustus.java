package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * Timer，移植自 Augustus：
 * 控制全局时间倍率。支持受伤时减速、落地伤害后强制倍率、脉冲式 blink。
 */
@ModuleInfo(aliases = {"Timer - Augustus"}, description = "时间倍率控制（移植自 Augustus）", category = Category.MOVEMENT)
public final class TimerAugustus extends Module {

    private final NumberValue base = new NumberValue("Time", this, 1.0, 0.1, 10.0, 2);
    private final BooleanValue timerAfterVelocity = new BooleanValue("TimerAfterVelocity", this, false);
    private final NumberValue timerAfterVelocityVal = new NumberValue("TimerAfterVelocityVal", this, 1.0, 0.1, 10.0, 2);
    private final BooleanValue timerAfterFallDamage = new BooleanValue("TimerAfterFallDamage", this, false);
    private final NumberValue timerAfterFallDamageVal = new NumberValue("TimerAfterFallDamageVal", this, 1.0, 0.1, 10.0, 2);

    private boolean lastHurtWasFallDamage;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        float current = aEg.timer.dzD;
        float target = (float) this.base.wo().doubleValue();
        if (aEg.thePlayer.hurtTime > 0) {
            if (this.timerAfterVelocity.wo() && !this.lastHurtWasFallDamage) {
                target = (float) this.timerAfterVelocityVal.wo().doubleValue();
            } else if (this.timerAfterFallDamage.wo() && this.lastHurtWasFallDamage) {
                target = (float) this.timerAfterFallDamageVal.wo().doubleValue();
            }
            if (aEg.thePlayer.fallDistance >= 3.0F) {
                this.lastHurtWasFallDamage = true;
            }
        } else {
            this.lastHurtWasFallDamage = false;
        }
        aEg.timer.dzD = Math.max(0.1F, target);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> aEg.timer.dzD = 1.0F;

    @Override
    public void onDisable() {
        aEg.timer.dzD = 1.0F;
    }
}
