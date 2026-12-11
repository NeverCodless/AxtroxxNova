package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;

/**
 * 移植自 Vape v4 的 Scaffold。
 * Vape 的 Legit 模式必须按住潜行键才铺，Telly Bridge 走底座的真实跳搭逻辑，
 * Keep Y 锁定起跳高度，Swing 控制是否发包挥臂。
 */
@ModuleInfo(aliases = {"Scaffold - Vape"}, description = "Vape 风格 Scaffold（Legit / Telly Bridge / Keep Y）", category = Category.PLAYER)
public final class ScaffoldVape extends ScaffoldBase {

    private final BooleanValue swing = new BooleanValue("Swing", this, true);

    public ScaffoldVape() {
        super(new String[]{"Normal", "Legit", "Telly Bridge", "Keep Y"}, "Normal", true, true);
    }

    /** Vape Legit：只有按住潜行才认为你在"手动搭"，否则完全不发放置包。 */
    @Override
    protected boolean allowPlacement(String currentMode) {
        if ("Legit".equals(currentMode)) {
            return aEg.gameSettings.keyBindSneak.isKeyDown();
        }
        return true;
    }

    @Override
    protected boolean shouldSwing() {
        return this.swing.wo();
    }
}
