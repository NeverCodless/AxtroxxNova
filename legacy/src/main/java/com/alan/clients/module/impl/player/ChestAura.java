package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * ChestAura：合并自 8 个客户端移植版，参数收敛为默认值（取自 Zen）。
 * 原各客户端预设差异均已作为模块内的可调 Value 暴露。
 */
@ModuleInfo(aliases = {"ChestAura"}, description = "ChestAura（8 个移植版本已合并）", category = Category.PLAYER)
public final class ChestAura extends ChestAuraBase {
    public ChestAura() {
        super(4.0, true, 120.0, 120.0, true, true);
    }
}
