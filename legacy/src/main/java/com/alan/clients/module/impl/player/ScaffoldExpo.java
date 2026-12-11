package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * 移植自 Expo 的 Scaffold。
 * 还原 Expo 的空中延迟（Air Delay）与 Down Place：起跳后要等 N tick 才允许补脚下方块，
 * 这是 Expo 防"起跳瞬间被 Grim 判定 Scaffold"的核心参数。
 */
@ModuleInfo(aliases = {"Scaffold - Expo"}, description = "Expo 风格 Scaffold（空中延迟 + Down Place）", category = Category.PLAYER)
public final class ScaffoldExpo extends ScaffoldBase {

    private final NumberValue airDelay = new NumberValue("Air Delay", this, 2.0, 0.0, 10.0, 1.0);
    private final NumberValue rotationSmoothing = new NumberValue("Rotation Smoothing", this, 14.0, 1.0, 60.0, 1.0);
    private final BooleanValue downPlace = new BooleanValue("Down Place", this, true);

    public ScaffoldExpo() {
        super(new String[]{"Normal", "Keep Y", "Telly"}, "Normal", true, true);
    }

    @Override
    protected boolean allowPlacement(String currentMode) {
        // 空中前 N tick 不放置，落地立即恢复
        return aEg.thePlayer.onGround || this.airTicks() >= this.airDelay.wo().intValue();
    }

    @Override
    protected double rotationSpeed() {
        return this.rotationSmoothing.wo().doubleValue();
    }

    /** Down Place：空中额外把脚下补一层，防止 1 格延迟掉下去。 */
    @Override
    protected void placeExtra(String currentMode) {
        if (this.downPlace.wo() && !aEg.thePlayer.onGround) {
            super.placeExtra(currentMode);
        }
    }
}
