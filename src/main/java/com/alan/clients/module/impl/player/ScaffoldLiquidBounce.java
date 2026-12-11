package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;

/**
 * 移植自 LiquidBounce (NightX) 的 Scaffold。
 * Tower Mode 保留原版五档：Jump / StableMotion / ConstantMotion / Watchdog / Float，
 * 每档的起跳初速度不同，Jump 档的 JumpMotion 可调（0.3681289 ~ 0.79）。
 */
@ModuleInfo(aliases = {"Scaffold - LiquidBounce"}, description = "LiquidBounce 风格 Scaffold（五档 Tower）", category = Category.PLAYER)
public final class ScaffoldLiquidBounce extends ScaffoldBase {

    private final ModeValue towerMode = new ModeValue("Tower Mode", this)
            .add(new SubMode("Jump")).add(new SubMode("StableMotion")).add(new SubMode("ConstantMotion"))
            .add(new SubMode("Watchdog")).add(new SubMode("Float")).setDefault("Jump");
    private final NumberValue jumpMotion = new NumberValue("Jump Motion", this, 0.42, 0.3681289, 0.79, 0.0001);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);

    public ScaffoldLiquidBounce() {
        super(new String[]{"Normal", "Tower"}, "Normal", true, true);
    }

    @Override
    protected double towerMotion() {
        switch (this.towerMode.wo().getName()) {
            case "StableMotion":
                return 0.41982;
            case "ConstantMotion":
                return 0.42;
            case "Watchdog":
                return 0.42;
            case "Float":
                // Float 档不是跳，而是持续给一个很小的上升速度，避免被服务端拉回
                return 0.06;
            default:
                return this.jumpMotion.wo().doubleValue();
        }
    }

    @Override
    protected boolean shouldSwing() {
        return this.swing.wo();
    }
}
