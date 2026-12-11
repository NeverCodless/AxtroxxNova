package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;

/**
 * Boost，移植自 RavenB4：
 * 开启后临时提高客户端计时器倍率，达到设定 tick 数自动关闭。
 * 关闭时恢复开启前的倍率，避免覆盖用户正在使用的 Timer。
 */
@ModuleInfo(aliases = {"Boost - RavenB4"}, description = "临时加速计时器（移植自 RavenB4）", category = Category.MOVEMENT)
public final class BoostRavenB4 extends Module {

    private final NumberValue boostTicks = new NumberValue("Boost ticks", this, 20.0, 1.0, 100.0, 1.0);
    private final NumberValue multiplier = new NumberValue("Multiplier", this, 1.5, 0.1, 10.0, 0.05);

    private int ticks;
    private float previousTimerSpeed = 1.0F;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.timer == null) {
            this.ticks = 0;
            return;
        }
        if (this.ticks++ >= this.boostTicks.wo().intValue()) {
            this.toggle();
            return;
        }
        aEg.timer.dzD = this.multiplier.wo().floatValue();
    };

    @Override
    public void onEnable() {
        this.ticks = 0;
        this.previousTimerSpeed = aEg.timer == null ? 1.0F : aEg.timer.dzD;
    }

    @Override
    public void onDisable() {
        this.ticks = 0;
        if (aEg.timer != null) {
            aEg.timer.dzD = this.previousTimerSpeed;
        }
        // 关闭时必须把全局 timer 倍率复位，否则会永久沿用本模块最后一次写入的档位
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
    }
}
