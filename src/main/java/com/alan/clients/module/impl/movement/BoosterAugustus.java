package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.NumberValue;
import org.lwjgl.input.Keyboard;

/**
 * Booster，移植自 Augustus：
 * 按住绑定键时临时拉高时间倍率，松开或达到持续时长后恢复，用于快速推进。
 */
@ModuleInfo(aliases = {"Booster - Augustus"}, description = "临时加速（移植自 Augustus）", category = Category.MOVEMENT)
public final class BoosterAugustus extends Module {

    private final NumberValue boostTicks = new NumberValue("Boost Ticks", this, 2.0, 0.0, 20.0, 1.0);
    private final NumberValue delay = new NumberValue("Delay (ms)", this, 2000.0, 0.0, 10000.0, 100.0);

    private float savedTimer;
    private long lastBoostAt;
    private int boostRemaining;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.timer == null) {
            return;
        }
        boolean keyDown = this.getKey() != 0 && Keyboard.isKeyDown(this.getKey());
        if (keyDown && System.currentTimeMillis() - this.lastBoostAt >= this.delay.wo().longValue()) {
            if (this.boostRemaining <= 0) {
                this.savedTimer = aEg.timer.dzD;
            }
            this.boostRemaining = this.boostTicks.wo().intValue();
            this.lastBoostAt = System.currentTimeMillis();
        }
        if (this.boostRemaining > 0) {
            aEg.timer.dzD = 4.0F;
            --this.boostRemaining;
        } else if (this.savedTimer > 0.0F) {
            aEg.timer.dzD = this.savedTimer;
            this.savedTimer = 0.0F;
        }
    };

    @Override
    public void onEnable() {
        this.savedTimer = aEg.timer != null ? aEg.timer.dzD : 1.0F;
        this.boostRemaining = 0;
        this.lastBoostAt = System.currentTimeMillis();
    }

    @Override
    public void onDisable() {
        if (aEg.timer != null) {
            aEg.timer.dzD = 1.0F;
        }
        this.savedTimer = 0.0F;
        this.boostRemaining = 0;
    }
}
