package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;

/**
 * 移植自 Zen 的 Scaffold。
 * 模式与设置来自 Zen 源码：Mode(Normal / Telly Bridge / Old Telly / Keep Y)，
 * Eagle / Snap / Rotation Tick / Clutch 都是真实生效的开关，不是占位。
 */
@ModuleInfo(aliases = {"Scaffold - Zen"}, description = "Zen 风格 Scaffold（Eagle + Snap + Clutch）", category = Category.PLAYER)
public final class ScaffoldZen extends ScaffoldBase {

    private final BooleanValue eagle = new BooleanValue("Eagle", this, true);
    private final BooleanValue snap = new BooleanValue("Snap", this, true);
    private final BooleanValue clutch = new BooleanValue("Clutch", this, true);
    private final NumberValue rotationTick = new NumberValue("Rotation Tick", this, 3.0, 1.0, 6.0, 1.0);

    public ScaffoldZen() {
        super(new String[]{"Normal", "Telly Bridge", "Old Telly", "Keep Y"}, "Normal", true, true);
    }

    /** Zen 的 Eagle 只在 Normal 模式下工作，其他模式交给各自的跳/铺逻辑。 */
    @Override
    protected boolean eagleSneak() {
        return this.eagle.wo() && "Normal".equals(this.mode.wo().getName());
    }

    /** Snap：转向直接拉满，不再插值。 */
    @Override
    protected double rotationSpeed() {
        return this.snap.wo() ? 180.0 : super.rotationSpeed();
    }

    @Override
    protected int rotationTickDelay() {
        return this.rotationTick.wo().intValue();
    }

    /** Clutch 关闭时，Normal 模式在空中不再往脚下补方块（会直接掉下去）。 */
    @Override
    protected boolean allowPlacement(String currentMode) {
        return this.clutch.wo() || aEg.thePlayer.onGround || !"Normal".equals(currentMode);
    }
}
