package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Scaffold - Loftily 移植。
 * 参数保留原客户端默认手感。
 */
@ModuleInfo(aliases = {"Scaffold - Loftily"}, description = "Loftily 风格 Scaffold（Normal / Telly）", category = Category.PLAYER)
public final class ScaffoldLoftily extends ScaffoldBase {
    public ScaffoldLoftily() {
        super(new String[]{"Normal", "Telly Bridge", "Keep Y"}, "Normal", true, true);
    }
}
