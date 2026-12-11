package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;

/**
 * 移植自 Onyx 的 Scaffold。
 * Onyx 的 Scaffold 设置名被字符串加密，这里按行为还原：Tower 模式 + Swing 开关，
 * 其余走底座统一的 Normal / Telly 放置。
 */
@ModuleInfo(aliases = {"Scaffold - Onyx"}, description = "Onyx 风格 Scaffold（Tower + Swing）", category = Category.PLAYER)
public final class ScaffoldOnyx extends ScaffoldBase {

    private final BooleanValue swing = new BooleanValue("Swing", this, true);

    public ScaffoldOnyx() {
        super(new String[]{"Normal", "Telly", "Tower"}, "Normal", true, true);
    }

    @Override
    protected boolean shouldSwing() {
        return this.swing.wo();
    }
}
