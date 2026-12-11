package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * 移植自 Myau 的 Scaffold。
 * 保留 Myau 的 Tower Mode 五档（Vanilla / Extra / Telly / Hypixel）与 Safe Walk、Swing。
 * Tower 的初速度按档位真实区分，Extra 的 0.5 明显比 Vanilla 快一档。
 */
@ModuleInfo(aliases = {"Scaffold - Myau"}, description = "Myau 风格 Scaffold（五档 Tower + SafeWalk）", category = Category.PLAYER)
public final class ScaffoldMyau extends ScaffoldBase {

    private final ModeValue towerMode = new ModeValue("Tower Mode", this)
            .add(new SubMode("None")).add(new SubMode("Vanilla")).add(new SubMode("Extra"))
            .add(new SubMode("Telly")).add(new SubMode("Hypixel")).setDefault("Vanilla");
    private final BooleanValue safeWalk = new BooleanValue("Safe Walk", this, true);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);

    public ScaffoldMyau() {
        super(new String[]{"Normal", "Telly", "Keep Y"}, "Normal", true, true);
    }

    @Override
    protected double towerMotion() {
        switch (this.towerMode.wo().getName()) {
            case "Extra":
                return 0.5;
            case "Telly":
            case "Hypixel":
                return 0.42;
            case "None":
                return 0.0;
            default:
                return 0.42;
        }
    }

    /** Tower Mode = None 时彻底禁用底座里的塔逻辑。 */
    @Override
    protected boolean towerAllowed() {
        return !"None".equals(this.towerMode.wo().getName());
    }

    /** Myau 的 Safe Walk 就是踩空自动潜行。 */
    @Override
    protected boolean eagleSneak() {
        return this.safeWalk.wo();
    }

    @Override
    protected boolean shouldSwing() {
        return this.swing.wo();
    }
}
